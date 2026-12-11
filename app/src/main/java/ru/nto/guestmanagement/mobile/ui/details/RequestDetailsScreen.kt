package ru.nto.guestmanagement.mobile.ui.details

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import ru.nto.guestmanagement.mobile.R
import ru.nto.guestmanagement.mobile.data.ApiResult
import ru.nto.guestmanagement.mobile.data.RequestDetails
import ru.nto.guestmanagement.mobile.data.RequestStatus
import ru.nto.guestmanagement.mobile.data.RequestsApi
import ru.nto.guestmanagement.mobile.data.formatDateTime
import ru.nto.guestmanagement.mobile.di.AppContainer
import ru.nto.guestmanagement.mobile.ui.TestIds
import ru.nto.guestmanagement.mobile.ui.common.StatusLabel
import ru.nto.guestmanagement.mobile.ui.common.containerViewModel
import ru.nto.guestmanagement.mobile.ui.refresh.RefreshGate
import ru.nto.guestmanagement.mobile.ui.refresh.ResumeEffect

@Composable
fun RequestDetailsScreen(
    container: AppContainer,
    requestId: Long,
    onBack: () -> Unit,
    onSessionExpired: () -> Unit,
) {
    val model = containerViewModel { RequestDetailsViewModel(container, requestId) }
    val state = model.state
    ResumeEffect(model::refresh)
    BackHandler(onBack = onBack)
    LaunchedEffect(state.expired) {
        if (state.expired) onSessionExpired()
    }

    Column(
        modifier = Modifier.fillMaxSize().background(DetailsBackground).safeDrawingPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(
                onClick = onBack,
                modifier = Modifier.testTag(TestIds.DETAILS_BACK),
                colors = ButtonDefaults.textButtonColors(contentColor = DetailsSecondary),
            ) {
                Text(stringResource(R.string.action_back))
            }
            Text(
                stringResource(R.string.details_title),
                modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
                style = MaterialTheme.typography.headlineSmall,
                color = DetailsInk,
                fontWeight = FontWeight.SemiBold,
            )
            TextButton(
                onClick = model::refresh,
                modifier = Modifier.testTag(TestIds.DETAILS_REFRESH),
                colors = ButtonDefaults.textButtonColors(contentColor = DetailsInk),
            ) {
                Text(stringResource(R.string.action_refresh))
            }
        }
        if (state.loading || state.cancelling) LinearProgressIndicator(Modifier.fillMaxWidth(), color = DetailsInk, trackColor = DetailsBorder)
        if (state.failed && state.details != null) {
            Text(stringResource(R.string.offline), Modifier.testTag(TestIds.DETAILS_OFFLINE), color = DetailsSecondary)
        }
        state.cancelError?.let {
            Text(
                stringResource(it), Modifier.testTag(TestIds.DETAILS_CANCEL_ERROR),
                color = DetailsInk,
            )
        }
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val details = state.details
            if (details != null) {
                DetailsContent(details)
            } else if (state.failed) {
                Text(
                    stringResource(R.string.details_error),
                    Modifier.testTag(TestIds.DETAILS_ERROR),
                    color = DetailsInk,
                )
                Button(
                    onClick = model::refresh,
                    modifier = Modifier.testTag(TestIds.DETAILS_RETRY),
                    shape = DetailsShape,
                    colors = ButtonDefaults.buttonColors(containerColor = DetailsInk, contentColor = Color.White),
                ) {
                    Text(stringResource(R.string.action_retry))
                }
            }
        }
        if (state.details?.status == RequestStatus.PENDING) {
            OutlinedButton(
                onClick = model::askCancel,
                shape = DetailsShape,
                border = BorderStroke(1.dp, DetailsBorder),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = DetailsInk,
                    disabledContentColor = DetailsSecondary,
                ),
                enabled = !state.cancelling,
                modifier = Modifier.fillMaxWidth().testTag(TestIds.DETAILS_CANCEL),
            ) {
                Text(stringResource(R.string.details_cancel))
            }
        }
    }

    if (state.confirming) {
        AlertDialog(
            onDismissRequest = model::dismissCancel,
            shape = DetailsShape,
            containerColor = Color.White,
            titleContentColor = DetailsInk,
            textContentColor = DetailsSecondary,
            tonalElevation = 0.dp,
            title = { Text(stringResource(R.string.details_cancel_title)) },
            text = { Text(stringResource(R.string.details_cancel_text)) },
            confirmButton = {
                TextButton(
                    onClick = model::cancel,
                    modifier = Modifier.testTag(TestIds.DETAILS_CANCEL_CONFIRM),
                    colors = ButtonDefaults.textButtonColors(contentColor = DetailsInk),
                ) {
                    Text(stringResource(R.string.details_cancel))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = model::dismissCancel,
                    modifier = Modifier.testTag(TestIds.DETAILS_CANCEL_DISMISS),
                    colors = ButtonDefaults.textButtonColors(contentColor = DetailsSecondary),
                ) {
                    Text(stringResource(R.string.action_back))
                }
            },
        )
    }
}

@Composable
private fun DetailsContent(details: RequestDetails) {
    DetailsSection {
        DetailLabel(R.string.details_label_name)
        Text(
            details.fullName,
            Modifier.testTag(TestIds.DETAILS_NAME),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
        )
        HorizontalDivider(color = DetailsBorder)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                DetailField(R.string.details_label_id, details.id.toString(), TestIds.DETAILS_ID)
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                DetailLabel(R.string.details_label_status)
                StatusLabel(details.status, TestIds.DETAILS_STATUS)
            }
        }
    }
    if (details.status == RequestStatus.REJECTED) {
        details.comment?.let {
            DetailsSection { DetailField(R.string.details_label_comment, it, TestIds.DETAILS_COMMENT) }
        }
    }
    DetailsSection {
        DetailField(R.string.details_label_phone, details.phone, TestIds.DETAILS_PHONE)
        details.organization?.takeIf { it.isNotBlank() }?.let {
            DetailField(R.string.details_label_organization, it, TestIds.DETAILS_ORGANIZATION)
        }
    }
    DetailsSection {
        DetailField(R.string.details_label_purpose, details.purpose, TestIds.DETAILS_PURPOSE)
    }
    DetailsSection {
        DetailField(R.string.details_label_from, formatDateTime(details.validFrom), TestIds.DETAILS_VALID_FROM)
        HorizontalDivider(color = DetailsBorder)
        DetailField(R.string.details_label_to, formatDateTime(details.validTo), TestIds.DETAILS_VALID_TO)
    }
    DetailsSection {
        DetailField(R.string.details_label_created, formatDateTime(details.createdAt), TestIds.DETAILS_CREATED_AT)
        HorizontalDivider(color = DetailsBorder)
        DetailField(R.string.details_label_updated, formatDateTime(details.updatedAt), TestIds.DETAILS_UPDATED_AT)
    }
}

@Composable
private fun DetailsSection(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = DetailsShape,
        color = Color.White,
        contentColor = DetailsInk,
        border = BorderStroke(1.dp, DetailsBorder),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

@Composable
private fun DetailField(label: Int, value: String, tag: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        DetailLabel(label)
        Text(value, Modifier.testTag(tag), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun DetailLabel(label: Int) {
    Text(
        stringResource(label),
        color = DetailsSecondary,
        style = MaterialTheme.typography.labelMedium,
    )
}

private val DetailsBackground = Color(0xFFF7F7F7)
private val DetailsInk = Color(0xFF141414)
private val DetailsSecondary = Color(0xFF5C5C5C)
private val DetailsBorder = Color(0xFFDEDEDE)
private val DetailsShape = RoundedCornerShape(14.dp)

private data class DetailsState(
    val details: RequestDetails? = null,
    val loading: Boolean = false,
    val failed: Boolean = false,
    val confirming: Boolean = false,
    val cancelling: Boolean = false,
    val cancelError: Int? = null,
    val expired: Boolean = false,
)

private class RequestDetailsViewModel(private val container: AppContainer, private val requestId: Long) : ViewModel() {
    private val api = RequestsApi(container.httpClient)
    private val gate = RefreshGate()
    var state by mutableStateOf(DetailsState())
        private set

    fun refresh() {
        if (state.cancelling || state.expired) return
        gate.launch(viewModelScope) {
            state = state.copy(loading = true)
            val code = container.session.current()
            if (code == null) {
                expireSession()
                return@launch
            }
            val result = api.get(code, requestId)
            currentCoroutineContext().ensureActive()
            when (result) {
                is ApiResult.Success -> state = state.copy(details = result.value, loading = false, failed = false)
                ApiResult.Unauthorized -> expireSession()
                else -> state = state.copy(loading = false, failed = true)
            }
        }
    }

    fun askCancel() {
        if (state.details?.status == RequestStatus.PENDING && !state.cancelling) {
            state = state.copy(confirming = true)
        }
    }

    fun dismissCancel() {
        state = state.copy(confirming = false)
    }

    fun cancel() {
        if (!state.confirming || state.cancelling || state.expired) return
        if (state.details?.status != RequestStatus.PENDING) {
            dismissCancel()
            return
        }
        gate.cancel()
        state = state.copy(confirming = false, cancelling = true, loading = false, cancelError = null)
        viewModelScope.launch {
            val code = container.session.current()
            if (code == null) {
                expireSession()
                return@launch
            }
            when (val result = api.cancel(code, requestId)) {
                is ApiResult.Success -> state = DetailsState(details = result.value)
                ApiResult.Unauthorized -> expireSession()
                is ApiResult.Conflict -> {
                    cancelFailed(R.string.details_cancel_conflict)
                    refresh()
                }
                ApiResult.Network, is ApiResult.Failure -> cancelFailed(R.string.details_cancel_network)
                else -> cancelFailed(R.string.details_cancel_other)
            }
        }
    }

    private fun cancelFailed(message: Int) {
        state = state.copy(cancelling = false, cancelError = message)
    }

    private suspend fun expireSession() {
        container.session.clear()
        state = DetailsState(expired = true)
    }
}
