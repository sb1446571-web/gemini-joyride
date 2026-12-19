package com.gemini.joyride.core

/** Small result type shared by every module. Never carries a raw API key. */
sealed interface Outcome<out T> {
    data class Success<out T>(val value: T) : Outcome<T>
    data class Failure(val error: AppError) : Outcome<Nothing>

    val valueOrNull: T?
        get() = when (this) { is Success -> value; is Failure -> null }

    companion object {
        fun <T> of(block: () -> T): Outcome<T> = try {
            Success(block())
        } catch (e: AppException) {
            Failure(e.error)
        } catch (e: Exception) {
            Failure(AppError(AppError.Kind.UNKNOWN, e.message ?: e::class.java.simpleName))
        }
    }
}

data class AppError(
    val kind: Kind,
    val message: String,
    val retryable: Boolean = false,
) {
    enum class Kind {
        INVALID_KEY, NETWORK, QUOTA, UNSUPPORTED_MODEL,
        PERMISSION, INVALID_RESPONSE, CAPTURE, UNKNOWN
    }
}

class AppException(val error: AppError) : Exception(error.message)

inline fun <T, R> Outcome<T>.map(transform: (T) -> R): Outcome<R> = when (this) {
    is Outcome.Success -> Outcome.Success(transform(value))
    is Outcome.Failure -> this
}
