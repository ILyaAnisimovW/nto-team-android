package ru.nto.guestmanagement.mobile.ui.form

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import ru.nto.guestmanagement.mobile.R
import ru.nto.guestmanagement.mobile.data.ApiResult
import ru.nto.guestmanagement.mobile.data.RequestsApi
import ru.nto.guestmanagement.mobile.di.AppContainer
import ru.nto.guestmanagement.mobile.ui.TestIds
import ru.nto.guestmanagement.mobile.ui.common.containerViewModel

@Composable
fun RequestFormScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onCreated: () -> Unit,
    onSessionExpired: () -> Unit,
) {
    val model = containerViewModel { RequestFormViewModel(container) }
    val state = model.state
    val focus = LocalFocusManager.current
    LaunchedEffect(state.outcome) {
        when (state.outcome) {
            FormOutcome.CREATED -> onCreated()
            FormOutcome.SESSION_EXPIRED -> onSessionExpired()
            null -> Unit
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(FormBackground).safeDrawingPadding().imePadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(
                onClick = onBack,
                modifier = Modifier.testTag(TestIds.FORM_BACK),
                colors = ButtonDefaults.textButtonColors(contentColor = FormSecondary),
            ) {
                Text(stringResource(R.string.action_back))
            }
            Text(
                stringResource(R.string.form_title),
                style = MaterialTheme.typography.headlineSmall,
                color = FormInk,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FormSection("Данные гостя", GuestFields, state, model::edit)
            FormSection("Время визита", VisitFields, state, model::edit)
        }
        HorizontalDivider(color = FormBorder)
        state.commonError?.let {
            Text(
                stringResource(it), Modifier.testTag(TestIds.FORM_ERROR_COMMON),
                color = FormInk, style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (state.sending) {
            LinearProgressIndicator(
                Modifier.fillMaxWidth().testTag(TestIds.FORM_LOADING),
                color = FormInk,
                trackColor = FormBorder,
            )
        }
        Button(
            onClick = {
                focus.clearFocus()
                model.submit()
            },
            enabled = !state.sending && state.outcome == null,
            modifier = Modifier.fillMaxWidth().testTag(TestIds.FORM_SUBMIT),
            shape = FormShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = FormInk,
                contentColor = Color.White,
                disabledContainerColor = FormBorder,
                disabledContentColor = FormSecondary,
            ),
        ) {
            Text(stringResource(R.string.form_submit))
        }
    }
}

@Composable
private fun FormSection(
    title: String,
    fields: List<FormField>,
    state: FormState,
    onEdit: (FormField, String) -> Unit,
) {
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = FormInk,
        unfocusedTextColor = FormInk,
        disabledTextColor = FormSecondary,
        errorTextColor = FormInk,
        cursorColor = FormInk,
        errorCursorColor = FormInk,
        focusedBorderColor = FormInk,
        unfocusedBorderColor = FormBorder,
        disabledBorderColor = FormBorder,
        errorBorderColor = FormInk,
        focusedLabelColor = FormInk,
        unfocusedLabelColor = FormSecondary,
        disabledLabelColor = FormSecondary,
        errorLabelColor = FormInk,
    )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = FormShape,
        color = Color.White,
        border = BorderStroke(1.dp, FormBorder),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = FormInk,
                fontWeight = FontWeight.SemiBold,
            )
            for (field in fields) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val error = state.serverErrors[field] ?: state.clientErrors[field]?.let { stringResource(it) }
                    OutlinedTextField(
                        value = state.values[field].orEmpty(),
                        onValueChange = { onEdit(field, it) },
                        label = { Text(stringResource(field.label)) },
                        enabled = !state.sending,
                        isError = error != null,
                        singleLine = field != FormField.PURPOSE,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = field.keyboard,
                            imeAction = if (field == FormField.TO) ImeAction.Done else ImeAction.Next,
                        ),
                        modifier = Modifier.fillMaxWidth().testTag(field.tag),
                        shape = FormShape,
                        colors = fieldColors,
                    )
                    if (error != null) {
                        Text(
                            error,
                            Modifier.padding(horizontal = 8.dp).testTag(field.errorTag),
                            color = FormInk,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }
}

private val FormBackground = Color(0xFFF7F7F7)
private val FormInk = Color(0xFF141414)
private val FormSecondary = Color(0xFF5C5C5C)
private val FormBorder = Color(0xFFDEDEDE)
private val FormShape = RoundedCornerShape(12.dp)

private val GuestFields = listOf(FormField.FULL_NAME, FormField.PHONE, FormField.ORGANIZATION, FormField.PURPOSE)
private val VisitFields = listOf(FormField.DATE, FormField.FROM, FormField.TO)

private enum class FormOutcome { CREATED, SESSION_EXPIRED }

private data class FormState(
    val values: Map<FormField, String> = emptyMap(),
    val clientErrors: Map<FormField, Int> = emptyMap(),
    val serverErrors: Map<FormField, String> = emptyMap(),
    val commonError: Int? = null,
    val sending: Boolean = false,
    val outcome: FormOutcome? = null,
)

private class RequestFormViewModel(private val container: AppContainer) : ViewModel() {
    private val api = RequestsApi(container.httpClient)
    private var attempted = false
    var state by mutableStateOf(FormState())
        private set

    fun edit(field: FormField, value: String) {
        if (state.sending || state.outcome != null) return
        val values = state.values + (field to value)
        state = state.copy(
            values = values,
            clientErrors = if (attempted) validateRequestForm(values, container.timeProvider.now()).errors else emptyMap(),
            serverErrors = state.serverErrors - field,
            commonError = null,
        )
    }

    fun submit() {
        if (state.sending || state.outcome != null) return
        attempted = true
        val validation = validateRequestForm(state.values, container.timeProvider.now())
        val body = validation.body
        state = state.copy(clientErrors = validation.errors, commonError = null, sending = body != null)
        if (body == null) return

        viewModelScope.launch {
            val code = container.session.current()
            if (code == null) {
                expireSession()
                return@launch
            }
            when (val result = api.create(code, body)) {
                is ApiResult.Success -> state = state.copy(sending = false, outcome = FormOutcome.CREATED)
                ApiResult.Unauthorized -> expireSession()
                is ApiResult.FieldErrors -> {
                    val errors = buildMap {
                        for (field in FormField.entries) {
                            field.serverKey?.let { result.errors[it] }?.let { put(field, it) }
                        }
                    }
                    state = state.copy(
                        sending = false,
                        serverErrors = errors,
                        commonError = if (errors.isEmpty()) R.string.form_error_other else null,
                    )
                }
                is ApiResult.Conflict -> showError(R.string.form_error_duplicate)
                ApiResult.Network, is ApiResult.Failure -> showError(R.string.form_error_network)
                ApiResult.NotFound -> showError(R.string.form_error_other)
            }
        }
    }

    private fun showError(message: Int) {
        state = state.copy(sending = false, commonError = message)
    }

    private suspend fun expireSession() {
        container.session.clear()
        state = state.copy(sending = false, outcome = FormOutcome.SESSION_EXPIRED)
    }
}
