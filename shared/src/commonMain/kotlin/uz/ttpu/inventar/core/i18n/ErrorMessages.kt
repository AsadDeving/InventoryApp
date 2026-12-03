package uz.ttpu.inventar.core.i18n

import uz.ttpu.inventar.core.AppError

/**
 * User-facing error text in uz / ru / en (NFT-4.1).
 * Kept in shared code so Android and iOS show exactly the same wording.
 */
fun AppError.message(language: Language): String {
    val (uz, ru, en) = when (this) {
        AppError.NoConnection -> Triple(
            "Internet aloqasi yo'q. Ulanishni tekshiring.",
            "Нет подключения к интернету. Проверьте соединение.",
            "No internet connection. Check your network.",
        )
        AppError.Timeout -> Triple(
            "Server javob bermadi. Qayta urinib ko'ring.",
            "Сервер не ответил. Попробуйте ещё раз.",
            "The server did not respond. Try again.",
        )
        AppError.InvalidCredentials -> Triple(
            "Login yoki parol noto'g'ri.",
            "Неверный логин или пароль.",
            "Wrong username or password.",
        )
        AppError.InvalidSignIn -> Triple(
            "Login, parol yoki tasdiqlash kodini tekshiring.",
            "Проверьте логин, пароль и код подтверждения.",
            "Check your username, password, and verification code.",
        )
        AppError.AccountLocked -> Triple(
            "Hisob vaqtincha bloklandi: 5 marta noto'g'ri urinish.",
            "Учётная запись временно заблокирована: 5 неудачных попыток.",
            "Account temporarily locked after 5 failed attempts.",
        )
        AppError.TwoFactorInvalid -> Triple(
            "Tasdiqlash kodi noto'g'ri yoki muddati o'tgan.",
            "Код подтверждения неверен или истёк.",
            "The verification code is wrong or expired.",
        )
        AppError.SessionExpired -> Triple(
            "Sessiya tugadi. Qaytadan kiring.",
            "Сессия истекла. Войдите снова.",
            "Your session has ended. Please sign in again.",
        )
        AppError.DeviceRevoked -> Triple(
            "Bu qurilmaga kirish administrator tomonidan bekor qilindi.",
            "Доступ с этого устройства отозван администратором.",
            "An administrator revoked access for this device.",
        )
        AppError.Forbidden -> Triple(
            "Bu amal uchun huquqingiz yo'q.",
            "У вас нет прав на это действие.",
            "You don't have permission for this action.",
        )
        AppError.NotFound -> Triple(
            "Ma'lumot topilmadi.",
            "Данные не найдены.",
            "Not found.",
        )
        AppError.Conflict -> Triple(
            "Ma'lumot boshqa foydalanuvchi tomonidan o'zgartirilgan.",
            "Данные изменены другим пользователем.",
            "Someone else changed this record.",
        )
        is AppError.Validation -> detail?.let { Triple(it, it, it) } ?: Triple(
            "Kiritilgan ma'lumot noto'g'ri.",
            "Введены неверные данные.",
            "The entered data is invalid.",
        )
        is AppError.Server -> Triple(
            "Serverda xatolik ($status). Keyinroq urinib ko'ring.",
            "Ошибка сервера ($status). Попробуйте позже.",
            "Server error ($status). Try again later.",
        )
        is AppError.Unknown -> Triple(
            "Kutilmagan xatolik yuz berdi.",
            "Произошла непредвиденная ошибка.",
            "Something went wrong.",
        )
    }
    return when (language) {
        Language.UZ -> uz
        Language.RU -> ru
        Language.EN -> en
    }
}
