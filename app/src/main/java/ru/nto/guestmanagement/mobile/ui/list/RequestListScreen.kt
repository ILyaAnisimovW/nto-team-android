package ru.nto.guestmanagement.mobile.ui.list

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import ru.nto.guestmanagement.mobile.R
import ru.nto.guestmanagement.mobile.data.ApiResult
import ru.nto.guestmanagement.mobile.data.RequestStatus
import ru.nto.guestmanagement.mobile.data.RequestSummary
import ru.nto.guestmanagement.mobile.data.RequestsApi
import ru.nto.guestmanagement.mobile.data.formatDate
import ru.nto.guestmanagement.mobile.data.formatInterval
import ru.nto.guestmanagement.mobile.di.AppContainer
import ru.nto.guestmanagement.mobile.ui.TestIds
import ru.nto.guestmanagement.mobile.ui.common.StatusLabel
import ru.nto.guestmanagement.mobile.ui.common.containerViewModel
import ru.nto.guestmanagement.mobile.ui.refresh.RefreshGate
import ru.nto.guestmanagement.mobile.ui.refresh.ResumeEffect

@Composable
fun RequestListScreen(
    container: AppContainer,
    onOpenDetails: (Long) -> Unit,
    onAddRequest: () -> Unit,
    onLogout: () -> Unit,
    onSessionExpired: () -> Unit,
) {
    val model = containerViewModel { RequestListViewModel(container) }
    val state = model.state
    DisposableEffect(model) {
        onDispose { model.cancelRefresh() }
    }
    ResumeEffect(model::refresh)
    LaunchedEffect(state.exit) {
        when (state.exit) {
            ListExit.LOGOUT -> onLogout()
            ListExit.EXPIRED -> onSessionExpired()
            null -> Unit
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(ListBackground).safeDrawingPadding().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.list_title),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.headlineMedium,
                color = ListInk,
                fontWeight = FontWeight.SemiBold,
            )
            TextButton(
                onClick = model::logout,
                modifier = Modifier.testTag(TestIds.REQUESTS_LOGOUT),
                colors = ButtonDefaults.textButtonColors(contentColor = ListSecondary),
            ) {
                Text(stringResource(R.string.action_logout))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onAddRequest,
                modifier = Modifier.weight(1f).testTag(TestIds.REQUESTS_ADD),
                shape = ListShape,
                colors = ButtonDefaults.buttonColors(containerColor = ListInk, contentColor = Color.White),
            ) {
                Text(stringResource(R.string.action_add))
            }
            OutlinedButton(
                onClick = model::refresh,
                modifier = Modifier.testTag(TestIds.REQUESTS_REFRESH),
                shape = ListShape,
                border = BorderStroke(1.dp, ListBorder),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = ListInk),
                contentPadding = PaddingValues(horizontal = 14.dp),
            ) {
                Text(stringResource(R.string.action_refresh))
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (filter in filters) {
                val selected = state.filter == filter.status
                FilterChip(
                    selected = selected,
                    onClick = { model.select(filter.status) },
                    label = { Text(stringResource(filter.label)) },
                    modifier = Modifier.testTag(filter.tag),
                    shape = ListShape,
                    border = BorderStroke(1.dp, if (selected) ListInk else ListBorder),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = Color.White,
                        labelColor = ListInk,
                        selectedContainerColor = ListInk,
                        selectedLabelColor = Color.White,
                    ),
                )
            }
        }
        if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = ListInk, trackColor = ListBorder)
        if (state.failed) {
            if (state.items == null) {
                Text(
                    stringResource(R.string.list_error),
                    Modifier.testTag(TestIds.REQUESTS_ERROR),
                    color = ListInk,
                )
            } else {
                Text(stringResource(R.string.offline), Modifier.testTag(TestIds.REQUESTS_OFFLINE), color = ListSecondary)
            }
        }
        val items = state.items
        if (items?.isEmpty() == true) {
            Text(stringResource(R.string.list_empty), Modifier.testTag(TestIds.REQUESTS_EMPTY), color = ListSecondary)
        }
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 12.dp),
        ) {
            itemsIndexed(items.orEmpty(), key = { _, request -> request.id }) { index, request ->
                RequestCard(request, index) { onOpenDetails(request.id) }
            }
        }
    }
}

@Composable
private fun RequestCard(request: RequestSummary, index: Int, onOpen: () -> Unit) {
    val open by rememberUpdatedState(onOpen)
    Card(
        modifier = Modifier.fillMaxWidth().testTag(TestIds.requestsPos(index))
            .semantics {
                role = Role.Button
                onClick {
                    open()
                    true
                }
            }
            .onKeyEvent { event ->
                val activate = event.type == KeyEventType.KeyUp &&
                    (event.key == Key.Enter || event.key == Key.Spacebar)
                if (activate) open()
                activate
            }
            .focusable()
            .pointerInput(request.id) { detectTapGestures { open() } },
        shape = ListShape,
        colors = CardDefaults.cardColors(containerColor = Color.White, contentColor = ListInk),
        border = BorderStroke(1.dp, ListBorder),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                request.fullName,
                Modifier.testTag(TestIds.REQUEST_NAME),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(
                        formatDate(request.validFrom), Modifier.testTag(TestIds.REQUEST_DATE),
                        style = MaterialTheme.typography.bodySmall, color = ListSecondary,
                    )
                    Text(
                        formatInterval(request.validFrom, request.validTo), Modifier.testTag(TestIds.REQUEST_TIME),
                        style = MaterialTheme.typography.bodySmall, color = ListSecondary,
                    )
                }
                StatusLabel(request.status, TestIds.REQUEST_STATUS)
            }
        }
    }
}

private val ListBackground = Color(0xFFF7F7F7)
private val ListInk = Color(0xFF141414)
private val ListSecondary = Color(0xFF5C5C5C)
private val ListBorder = Color(0xFFDEDEDE)
private val ListShape = RoundedCornerShape(12.dp)

private data class ListFilter(val status: RequestStatus?, val label: Int, val tag: String)

private val filters = listOf(
    ListFilter(null, R.string.filter_all, TestIds.REQUESTS_FILTER_ALL),
    ListFilter(RequestStatus.PENDING, R.string.filter_pending, TestIds.REQUESTS_FILTER_PENDING),
    ListFilter(RequestStatus.APPROVED, R.string.filter_approved, TestIds.REQUESTS_FILTER_APPROVED),
    ListFilter(RequestStatus.REJECTED, R.string.filter_rejected, TestIds.REQUESTS_FILTER_REJECTED),
    ListFilter(RequestStatus.CANCELLED, R.string.filter_cancelled, TestIds.REQUESTS_FILTER_CANCELLED),
)

private enum class ListExit { LOGOUT, EXPIRED }

private data class RequestListState(
    val filter: RequestStatus? = null,
    val items: List<RequestSummary>? = null,
    val loading: Boolean = false,
    val failed: Boolean = false,
    val exit: ListExit? = null,
)

private class RequestListViewModel(private val container: AppContainer) : ViewModel() {
    private val api = RequestsApi(container.httpClient)
    private val gate = RefreshGate()
    private var endingSession = false
    var state by mutableStateOf(RequestListState())
        private set

    fun select(filter: RequestStatus?) {
        if (endingSession || state.filter == filter) return
        gate.cancel()
        state = RequestListState(filter = filter)
        refresh()
    }

    fun refresh() {
        if (endingSession) return
        val filter = state.filter
        gate.launch(viewModelScope) {
            state = state.copy(loading = true)
            val code = container.session.current()
            if (code == null) {
                endSession(ListExit.EXPIRED)
                return@launch
            }
            val result = api.list(code, filter)
            currentCoroutineContext().ensureActive()
            when (result) {
                is ApiResult.Success -> state = state.copy(items = result.value, loading = false, failed = false)
                ApiResult.Unauthorized -> endSession(ListExit.EXPIRED)
                else -> state = state.copy(loading = false, failed = true)
            }
        }
    }

    fun logout() = endSession(ListExit.LOGOUT)

    fun cancelRefresh() = gate.cancel()

    private fun endSession(reason: ListExit) {
        if (endingSession) return
        endingSession = true
        gate.cancel()
        viewModelScope.launch {
            container.session.clear()
            state = RequestListState(exit = reason)
        }
    }
}
