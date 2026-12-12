package runee.`fun`.runeesync

import android.content.Context
import androidx.annotation.StringRes

/** Galat yang pesannya ditampilkan ke pengguna. Pesan dibentuk dari resource, bukan teks Indonesia hardcoded. */
open class UserStateException(@StringRes val resId: Int, vararg val args: Any) :
    IllegalStateException("user:$resId")

open class UserArgException(@StringRes val resId: Int, vararg val args: Any) :
    IllegalArgumentException("user:$resId")

internal fun userCheck(ok: Boolean, @StringRes resId: Int, vararg args: Any) {
    if (!ok) throw UserStateException(resId, *args)
}

internal fun userRequire(ok: Boolean, @StringRes resId: Int, vararg args: Any) {
    if (!ok) throw UserArgException(resId, *args)
}

internal fun userFail(@StringRes resId: Int, vararg args: Any): Nothing =
    throw UserStateException(resId, *args)

internal fun <T : Any> userNotNull(value: T?, @StringRes resId: Int, vararg args: Any): T =
    value ?: throw UserStateException(resId, *args)

/** Pesan yang sudah dilokalkan untuk ditampilkan; null bila galat tidak punya pesan. */
fun Throwable.userText(context: Context): String? = when (this) {
    is UserStateException -> context.getString(resId, *args)
    is UserArgException -> context.getString(resId, *args)
    else -> message
}
