package io.legado.app.help.coroutine

import io.legado.app.utils.printOnDebug
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.DisposableHandle
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.CoroutineContext
import io.legado.app.utils.TimeoutCancellationException as AsyncTimeoutCancellationException

private typealias Action = suspend CoroutineScope.() -> Unit

/**
 * 链式协程。任务结束后注册的回调也能收到结果；onStart 和 timeout 需在执行前设置。
 */
@Suppress("unused", "MemberVisibilityCanBePrivate")
class Coroutine<T>(
    private val scope: CoroutineScope,
    context: CoroutineContext = Dispatchers.IO,
    private val startOption: CoroutineStart = CoroutineStart.DEFAULT,
    private val executeContext: CoroutineContext = Dispatchers.Main,
    private val semaphore: Semaphore? = null,
    block: suspend CoroutineScope.() -> T
) {

    companion object {

        private val DEFAULT = MainScope()

        fun <T> async(
            scope: CoroutineScope = DEFAULT,
            context: CoroutineContext = Dispatchers.IO,
            start: CoroutineStart = CoroutineStart.DEFAULT,
            executeContext: CoroutineContext = Dispatchers.Main,
            semaphore: Semaphore? = null,
            block: suspend CoroutineScope.() -> T
        ): Coroutine<T> {
            return Coroutine(scope, context, start, executeContext, semaphore, block)
        }

    }

    private enum class Phase { PENDING, RUNNING, DELIVERING, IDLE, CLOSED }

    // 结果发布、回调入队和交付权的转移都在同一把锁内，用户代码始终在锁外执行。
    private val lock = Any()
    private var phase = Phase.PENDING
    private var start: Action? = null
    private var result: Result<T>? = null
    private var errorDelivered = false
    private var errorReturn: (() -> T?)? = null
    private val successes = ArrayDeque<suspend CoroutineScope.(T) -> Unit>()
    private val errors = ArrayDeque<suspend CoroutineScope.(Throwable) -> Unit>()
    private val finalizers = ArrayDeque<Action>()

    @Volatile
    private var timeMillis = 0L

    private val job: Job = scope.launch(executeContext, start = startOption) {
        semaphore?.acquire()
        try {
            val outcome = executeBlock(context, block)
            ensureActive()
            synchronized(lock) {
                result = outcome
                phase = Phase.DELIVERING
            }
            deliverCallbacks()
        } finally {
            semaphore?.release()
        }
    }.also { it.invokeOnCompletion(::closeOnFailure) }

    val isCancelled: Boolean
        get() = job.isCancelled

    val isActive: Boolean
        get() = job.isActive

    val isCompleted: Boolean
        get() = job.isCompleted

    fun timeout(timeMillis: () -> Long): Coroutine<T> = timeout(timeMillis())

    fun timeout(timeMillis: Long): Coroutine<T> {
        this.timeMillis = timeMillis
        return this
    }

    fun onErrorReturn(value: () -> T?): Coroutine<T> = register {
        // 仅在失败时求值，已经交付的错误不能再次转为成功。
        if (!errorDelivered) errorReturn = value
    }

    fun onErrorReturn(value: T?): Coroutine<T> = onErrorReturn { value }

    fun onStart(
        context: CoroutineContext? = null,
        block: suspend CoroutineScope.() -> Unit
    ): Coroutine<T> {
        synchronized(lock) {
            if (phase == Phase.PENDING) start = { dispatch(context, block) }
        }
        return this
    }

    fun onSuccess(
        context: CoroutineContext? = null,
        block: suspend CoroutineScope.(T) -> Unit
    ): Coroutine<T> = register {
        successes.addLast { value -> dispatch(context) { block(value) } }
    }

    fun onError(
        context: CoroutineContext? = null,
        block: suspend CoroutineScope.(Throwable) -> Unit
    ): Coroutine<T> = register {
        errors.addLast { cause -> dispatch(context) { block(cause) } }
    }

    /** 如果协程被取消，不执行。 */
    fun onFinally(
        context: CoroutineContext? = null,
        block: suspend CoroutineScope.() -> Unit
    ): Coroutine<T> = register {
        finalizers.addLast { dispatch(context, block) }
    }

    fun onCancel(
        context: CoroutineContext? = null,
        block: suspend CoroutineScope.() -> Unit
    ): Coroutine<T> {
        // Job 保证每次注册只通知一次，也覆盖未启动即取消和取消后的注册。
        val callbackContext = if (context == null) executeContext else executeContext + context
        job.invokeOnCompletion { cause ->
            if (cause is CancellationException) {
                DEFAULT.launch(callbackContext.minusKey(Job), block = block)
            }
        }
        return this
    }

    fun cancel(cause: ActivelyCancelException = ActivelyCancelException()) {
        job.cancel(cause)
    }

    fun invokeOnCompletion(handler: CompletionHandler): DisposableHandle {
        return job.invokeOnCompletion(handler)
    }

    fun start() {
        job.start()
    }

    private suspend fun CoroutineScope.executeBlock(
        context: CoroutineContext,
        block: suspend CoroutineScope.() -> T
    ): Result<T> {
        val onStart = synchronized(lock) {
            phase = Phase.RUNNING
            start.also { start = null }
        }
        return try {
            onStart?.invoke(this)
            ensureActive()
            val timeout = timeMillis
            val value = withContext(context) {
                if (timeout > 0L) withTimeout(timeout, block) else block()
            }
            Result.success(value)
        } catch (e: Throwable) {
            failure(e)
        }
    }

    private fun CoroutineScope.failure(cause: Throwable): Result<T> {
        // 父任务已取消时，即使捕获的是超时或业务异常，也必须传播取消。
        ensureActive()
        if (cause is CancellationException && cause !is TimeoutCancellationException &&
            cause !is AsyncTimeoutCancellationException
        ) throw cause
        cause.printOnDebug()
        return Result.failure(cause)
    }

    private inline fun register(enqueue: () -> Unit): Coroutine<T> {
        synchronized(lock) {
            if (phase == Phase.CLOSED || job.isCancelled) return this
            enqueue()
            if (phase != Phase.IDLE) return this
            phase = Phase.DELIVERING
        }
        // 原任务已交出交付权；仅在正常完成后，才在原 scope 内补发。
        job.invokeOnCompletion { cause ->
            if (cause == null) {
                scope.launch(executeContext) { deliverCallbacks() }.invokeOnCompletion(::closeOnFailure)
            }
        }
        return this
    }

    private suspend fun CoroutineScope.deliverCallbacks() {
        var unhandled: Throwable? = null
        while (true) {
            ensureActive()
            val action = synchronized(lock) { nextCallback() } ?: break
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                // onError 抛错仍需执行 onFinally，随后将异常交回协程处理。
                if (unhandled == null) unhandled = e else unhandled.addSuppressed(e)
            }
        }
        unhandled?.let { throw it }
    }

    // 仅在 lock 内调用。先取走再执行，即使回调挂起或再次注册也不会重复交付。
    private fun nextCallback(): Action? {
        if (phase == Phase.CLOSED) return null
        val outcome = checkNotNull(result)
        val cause = outcome.exceptionOrNull()
        val fallback = errorReturn
        errorReturn = null
        if (cause == null) {
            successes.removeFirstOrNull()?.let { callback ->
                return {
                    updateResult {
                        callback(outcome.getOrThrow())
                        outcome
                    }
                }
            }
            errors.clear()
        } else {
            if (fallback != null) {
                return { updateResult { fallback()?.let { Result.success(it) } ?: outcome } }
            }
            successes.clear()
            errors.removeFirstOrNull()?.let { callback ->
                errorDelivered = true
                return { callback(cause) }
            }
        }
        finalizers.removeFirstOrNull()?.let { return it }
        phase = Phase.IDLE
        return null
    }

    // onSuccess 或降级逻辑本身失败时交给 onError，不重复执行已取出的回调。
    private suspend inline fun CoroutineScope.updateResult(block: () -> Result<T>) {
        val outcome = try {
            block()
        } catch (e: Throwable) {
            failure(e)
        }
        synchronized(lock) {
            if (phase != Phase.CLOSED) result = outcome
        }
    }

    private fun closeOnFailure(cause: Throwable?) {
        if (cause == null) return
        synchronized(lock) {
            phase = Phase.CLOSED
            start = null
            result = null
            errorReturn = null
            successes.clear()
            errors.clear()
            finalizers.clear()
        }
    }

    private suspend fun CoroutineScope.dispatch(context: CoroutineContext?, block: Action) {
        if (context == null) block() else withContext(context, block)
    }
}
