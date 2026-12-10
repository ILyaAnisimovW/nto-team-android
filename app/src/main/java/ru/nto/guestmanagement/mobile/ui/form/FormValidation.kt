package ru.nto.guestmanagement.mobile.ui.form

import androidx.compose.ui.text.input.KeyboardType
import ru.nto.guestmanagement.mobile.R
import ru.nto.guestmanagement.mobile.data.CreateRequestBody
import ru.nto.guestmanagement.mobile.data.toApi
import ru.nto.guestmanagement.mobile.ui.TestIds
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import java.util.Locale

internal enum class FormField(
    val label: Int,
    val tag: String,
    val errorTag: String,
    val serverKey: String?,
    val keyboard: KeyboardType = KeyboardType.Text,
) {
    FULL_NAME(R.string.form_full_name, TestIds.FORM_FULL_NAME, TestIds.FORM_ERROR_FULL_NAME, "fullName"),
    PHONE(R.string.form_phone, TestIds.FORM_PHONE, TestIds.FORM_ERROR_PHONE, "phone", KeyboardType.Phone),
    ORGANIZATION(R.string.form_organization, TestIds.FORM_ORGANIZATION, TestIds.FORM_ERROR_ORGANIZATION, "organization"),
    PURPOSE(R.string.form_purpose, TestIds.FORM_PURPOSE, TestIds.FORM_ERROR_PURPOSE, "purpose"),
    DATE(R.string.form_date, TestIds.FORM_DATE, TestIds.FORM_ERROR_DATE, null, KeyboardType.Ascii),
    FROM(R.string.form_time_from, TestIds.FORM_TIME_FROM, TestIds.FORM_ERROR_VALID_FROM, "validFrom", KeyboardType.Ascii),
    TO(R.string.form_time_to, TestIds.FORM_TIME_TO, TestIds.FORM_ERROR_VALID_TO, "validTo", KeyboardType.Ascii),
}

internal data class FormValidation(val body: CreateRequestBody?, val errors: Map<FormField, Int>)

private val datePattern = Regex("[0-9]{2}\\.[0-9]{2}\\.[0-9]{4}")
private val timePattern = Regex("[0-9]{2}:[0-9]{2}")
private val phonePattern = Regex("\\+7[0-9]{10}")
private val dateFormatter = DateTimeFormatter.ofPattern("dd.MM.uuuu", Locale.ROOT)
    .withResolverStyle(ResolverStyle.STRICT)

internal fun validateRequestForm(values: Map<FormField, String>, now: LocalDateTime): FormValidation {
    fun value(field: FormField) = values[field].orEmpty().trim()

    val name = value(FormField.FULL_NAME)
    val phone = value(FormField.PHONE)
    val organization = value(FormField.ORGANIZATION)
    val purpose = value(FormField.PURPOSE)
    val date = parseDate(value(FormField.DATE))
    val from = parseTime(value(FormField.FROM))
    val to = parseTime(value(FormField.TO))
    val errors = mutableMapOf<FormField, Int>()
    if (name.codePointCount(0, name.length) !in 5..150) errors[FormField.FULL_NAME] = R.string.form_error_full_name
    if (!phonePattern.matches(phone)) errors[FormField.PHONE] = R.string.form_error_phone
    if (organization.codePointCount(0, organization.length) > 150) {
        errors[FormField.ORGANIZATION] = R.string.form_error_organization
    }
    if (purpose.codePointCount(0, purpose.length) !in 5..200) errors[FormField.PURPOSE] = R.string.form_error_purpose
    if (date == null) errors[FormField.DATE] = R.string.form_error_date
    if (from == null) {
        errors[FormField.FROM] = R.string.form_error_time_from_format
    } else if (date != null && date.atTime(from) < now) {
        errors[FormField.FROM] = R.string.form_error_time_from_past
    }
    if (to == null) {
        errors[FormField.TO] = R.string.form_error_time_to_format
    } else if (from != null && to <= from) {
        errors[FormField.TO] = R.string.form_error_time_to_order
    }

    if (errors.isNotEmpty()) return FormValidation(null, errors)
    val day = checkNotNull(date)
    return FormValidation(
        CreateRequestBody(
            name, phone, organization.ifEmpty { null }, purpose,
            day.atTime(checkNotNull(from)).toApi(), day.atTime(checkNotNull(to)).toApi(),
        ),
        emptyMap(),
    )
}

private fun parseDate(value: String): LocalDate? {
    if (!datePattern.matches(value)) return null
    return try {
        LocalDate.parse(value, dateFormatter).takeIf { it.year > 0 }
    } catch (_: DateTimeParseException) {
        null
    }
}

private fun parseTime(value: String): LocalTime? {
    if (!timePattern.matches(value)) return null
    return try {
        LocalTime.parse(value)
    } catch (_: DateTimeParseException) {
        null
    }
}
