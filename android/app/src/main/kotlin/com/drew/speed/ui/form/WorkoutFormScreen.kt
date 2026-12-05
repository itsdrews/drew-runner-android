package com.drew.speed.ui.form

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drew.speed.R
import com.drew.speed.domain.validation.WorkoutField
import com.drew.speed.domain.validation.WorkoutFieldError
import com.drew.speed.domain.validation.WorkoutValidator
import com.drew.speed.ui.common.FormTextField
import com.drew.speed.ui.common.PrimaryButton
import com.drew.speed.ui.common.formatField
import com.drew.speed.ui.common.formatKm
import com.drew.speed.ui.common.resolve
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

@Composable
fun WorkoutFormScreen(onDone: () -> Unit, viewModel: WorkoutFormViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                WorkoutFormEvent.Done -> onDone()
                is WorkoutFormEvent.Message -> snackbar.showSnackbar(event.text.resolve(context))
            }
        }
    }

    WorkoutFormContent(
        state = state,
        snackbar = snackbar,
        onBack = onDone,
        onTitleChange = viewModel::onTitleChange,
        onDateChange = viewModel::onDateChange,
        onTimeChange = viewModel::onTimeChange,
        onDistanceChange = viewModel::onDistanceChange,
        onDurationChange = viewModel::onDurationChange,
        onSubmit = viewModel::submit,
        onDeleteClick = viewModel::onDeleteClick,
        onDeleteConfirm = viewModel::onDeleteConfirm,
        onDeleteDismiss = viewModel::onDeleteDismiss
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutFormContent(
    state: WorkoutFormUiState,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onTitleChange: (String) -> Unit,
    onDateChange: (LocalDate) -> Unit,
    onTimeChange: (LocalTime) -> Unit,
    onDistanceChange: (String) -> Unit,
    onDurationChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onDeleteClick: () -> Unit,
    onDeleteConfirm: () -> Unit,
    onDeleteDismiss: () -> Unit
) {
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showTimePicker by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(if (state.isEdit) R.string.form_title_edit else R.string.form_title_create))
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        if (state.isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }
        Column(
            modifier = Modifier
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FormTextField(
                value = state.title,
                onValueChange = onTitleChange,
                label = stringResource(R.string.form_activity),
                error = state.visibleError(WorkoutField.TITLE)?.message(),
                modifier = Modifier.testTag("form_title")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PickerField(
                    value = state.date?.formatField().orEmpty(),
                    label = stringResource(R.string.form_date),
                    actionLabel = stringResource(R.string.form_pick_date),
                    icon = { Icon(Icons.Filled.CalendarMonth, contentDescription = null) },
                    error = state.visibleError(WorkoutField.DATE)?.message(),
                    onClick = { showDatePicker = true },
                    modifier = Modifier.weight(1f)
                )
                PickerField(
                    value = state.time?.formatField().orEmpty(),
                    label = stringResource(R.string.form_time),
                    actionLabel = stringResource(R.string.form_pick_time),
                    icon = { Icon(Icons.Filled.Schedule, contentDescription = null) },
                    error = state.visibleError(WorkoutField.TIME)?.message(),
                    onClick = { showTimePicker = true },
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FormTextField(
                    value = state.distance,
                    onValueChange = onDistanceChange,
                    label = stringResource(R.string.form_distance),
                    error = state.visibleError(WorkoutField.DISTANCE)?.message(),
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f).testTag("form_distance")
                )
                FormTextField(
                    value = state.duration,
                    onValueChange = onDurationChange,
                    label = stringResource(R.string.form_duration),
                    error = state.visibleError(WorkoutField.DURATION)?.message(),
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done,
                    onImeAction = onSubmit,
                    modifier = Modifier.weight(1f).testTag("form_duration")
                )
            }
            PrimaryButton(
                text = stringResource(if (state.isEdit) R.string.form_update else R.string.form_save),
                onClick = onSubmit,
                enabled = state.canSubmit,
                loading = state.isSaving,
                modifier = Modifier.padding(top = 8.dp).testTag("form_submit")
            )
            if (state.isEdit) {
                OutlinedButton(
                    onClick = onDeleteClick,
                    enabled = !state.isBusy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                ) {
                    if (state.isDeleting) {
                        CircularProgressIndicator(strokeWidth = 2.dp)
                    } else {
                        Text(stringResource(R.string.form_delete), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        DatePickerModal(
            initial = state.date,
            onConfirm = {
                onDateChange(it)
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }
    if (showTimePicker) {
        TimePickerModal(
            initial = state.time,
            onConfirm = {
                onTimeChange(it)
                showTimePicker = false
            },
            onDismiss = { showTimePicker = false }
        )
    }
    if (state.showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = onDeleteDismiss,
            title = { Text(stringResource(R.string.form_delete_confirm_title)) },
            text = { Text(stringResource(R.string.form_delete_confirm_body, state.title)) },
            confirmButton = {
                TextButton(onClick = onDeleteConfirm) {
                    Text(stringResource(R.string.form_delete_confirm_action), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = onDeleteDismiss) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
}

/** Campo somente leitura que abre um seletor. Toda a área é clicável e anunciada como botão. */
@Composable
private fun PickerField(
    value: String,
    label: String,
    actionLabel: String,
    icon: @Composable () -> Unit,
    error: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = icon,
            isError = error != null,
            supportingText = error?.let { { Text(it) } },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        // Camada por cima: o TextField somente leitura não repassa cliques.
        Box(
            Modifier
                .matchParentSize()
                .padding(top = 8.dp, bottom = if (error != null) 24.dp else 0.dp)
                .clickable(onClickLabel = actionLabel, role = Role.Button, onClick = onClick)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DatePickerModal(initial: LocalDate?, onConfirm: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    // O DatePicker do Material trabalha com milissegundos em UTC à meia-noite.
    val todayUtc = remember { LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= todayUtc

            override fun isSelectableYear(year: Int) = year >= LocalDate.now().year
        }
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    state.selectedDateMillis?.let {
                        onConfirm(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                },
                enabled = state.selectedDateMillis != null
            ) { Text(stringResource(R.string.action_ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } }
    ) {
        DatePicker(state = state)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerModal(initial: LocalTime?, onConfirm: (LocalTime) -> Unit, onDismiss: () -> Unit) {
    val state = rememberTimePickerState(
        initialHour = initial?.hour ?: 6,
        initialMinute = initial?.minute ?: 0,
        is24Hour = true
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { onConfirm(LocalTime.of(state.hour, state.minute)) }) {
                Text(stringResource(R.string.action_ok))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
        text = { TimePicker(state = state) }
    )
}

@Composable
private fun WorkoutFieldError.message(): String = when (this) {
    WorkoutFieldError.TITLE_TOO_SHORT -> pluralStringResource(
        R.plurals.form_error_title,
        WorkoutValidator.MIN_TITLE_LENGTH,
        WorkoutValidator.MIN_TITLE_LENGTH
    )
    WorkoutFieldError.DATE_REQUIRED -> stringResource(R.string.form_error_date_required)
    WorkoutFieldError.TIME_REQUIRED -> stringResource(R.string.form_error_time_required)
    WorkoutFieldError.DATE_IN_PAST -> stringResource(R.string.form_error_date_past)
    WorkoutFieldError.DISTANCE_INVALID -> stringResource(R.string.form_error_distance_invalid)
    WorkoutFieldError.DISTANCE_TOO_SMALL -> stringResource(
        R.string.form_error_distance_small,
        WorkoutValidator.MIN_DISTANCE_KM.formatKm()
    )
    WorkoutFieldError.DURATION_INVALID -> stringResource(R.string.form_error_duration_invalid)
    WorkoutFieldError.DURATION_TOO_SMALL -> stringResource(
        R.string.form_error_duration_small,
        WorkoutValidator.MIN_DURATION_MIN
    )
}
