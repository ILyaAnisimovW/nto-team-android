package ru.nto.guestmanagement.mobile.ui.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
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
import java.io.IOException

@Composable
fun LoginScreen(container: AppContainer, sessionExpired: Boolean, onLoggedIn: () -> Unit) {
    val model = containerViewModel { LoginViewModel(container) }
    val focus = LocalFocusManager.current
    LaunchedEffect(model.loggedIn) {
        if (model.loggedIn) onLoggedIn()
    }
    fun submit() {
        if (model.canSubmit) {
            focus.clearFocus()
            model.submit()
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().safeDrawingPadding().imePadding()
            .verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.login_title), style = MaterialTheme.typography.headlineMedium)
        if (sessionExpired) {
            Text(
                stringResource(R.string.login_session_expired),
                Modifier.testTag(TestIds.AUTH_SESSION_EXPIRED),
                color = MaterialTheme.colorScheme.error,
            )
        }
        OutlinedTextField(
            value = model.code,
            onValueChange = model::edit,
            label = { Text(stringResource(R.string.login_code_label)) },
            enabled = !model.loading,
            singleLine = true,
            isError = model.error != null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            modifier = Modifier.fillMaxWidth().testTag(TestIds.AUTH_CODE),
        )
        model.error?.let {
            Text(stringResource(it), Modifier.testTag(TestIds.AUTH_ERROR), color = MaterialTheme.colorScheme.error)
        }
        Button(
            onClick = { submit() },
            enabled = model.canSubmit,
            modifier = Modifier.fillMaxWidth().testTag(TestIds.AUTH_SUBMIT),
        ) {
            Text(stringResource(R.string.login_submit))
        }
        if (model.loading) {
            CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally).testTag(TestIds.AUTH_LOADING))
        }
    }
}

private class LoginViewModel(private val container: AppContainer) : ViewModel() {
    private val api = RequestsApi(container.httpClient)
    private var checkingSession by mutableStateOf(true)
    var code by mutableStateOf("")
        private set
    var loading by mutableStateOf(false)
        private set
    var loggedIn by mutableStateOf(false)
        private set
    var error by mutableStateOf<Int?>(null)
        private set

    val canSubmit: Boolean
        get() = !checkingSession && !loading && !loggedIn && employeeCode.matches(code)

    init {
        viewModelScope.launch {
            try {
                loggedIn = container.session.current() != null
            } catch (_: IOException) {
                error = R.string.login_error_other
            } finally {
                checkingSession = false
            }
        }
    }

    fun edit(value: String) {
        if (!loading) {
            code = value
            error = null
        }
    }

    fun submit() {
        if (!canSubmit) return
        val submittedCode = code
        loading = true
        error = null
        viewModelScope.launch {
            try {
                when (api.auth(submittedCode)) {
                    is ApiResult.Success -> {
                        container.session.save(submittedCode)
                        loggedIn = true
                    }
                    ApiResult.Unauthorized -> error = R.string.login_error_unknown_code
                    ApiResult.Network, is ApiResult.Failure -> error = R.string.login_error_network
                    else -> error = R.string.login_error_other
                }
            } catch (_: IOException) {
                error = R.string.login_error_other
            } finally {
                loading = false
            }
        }
    }
}

private val employeeCode = Regex("[A-Za-z0-9]{4}")
