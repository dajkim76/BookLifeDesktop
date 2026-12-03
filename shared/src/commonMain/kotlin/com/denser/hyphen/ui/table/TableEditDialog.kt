package com.denser.hyphen.ui.table

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.denser.hyphen.model.TableData
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.*

internal object TableEditOperations {
    fun getAddColumnIndex(selectedCol: Int?, colCount: Int): Int {
        return when {
            selectedCol != null && selectedCol in 0 until colCount -> selectedCol + 1
            else -> colCount
        }.coerceIn(0, colCount)
    }

    fun getRemoveColumnIndex(selectedCol: Int?, colCount: Int): Int? {
        if (colCount <= 1) return null
        return when {
            selectedCol != null && selectedCol in 0 until colCount -> selectedCol
            else -> colCount - 1
        }
    }

    fun getAddRowIndex(selectedRow: Int?, rowCount: Int): Int {
        return when {
            selectedRow != null && selectedRow >= -1 && selectedRow < rowCount -> selectedRow + 1
            else -> rowCount
        }.coerceIn(0, rowCount)
    }

    fun getRemoveRowIndex(selectedRow: Int?, rowCount: Int): Int? {
        if (rowCount <= 1) return null
        if (selectedRow == -1) return null
        return when {
            selectedRow != null && selectedRow in 0 until rowCount -> selectedRow
            else -> rowCount - 1
        }
    }
}

@Composable
fun TableEditDialog(
    initialTable: TableData,
    onDismiss: () -> Unit,
    onConfirm: (TableData) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val isDark = isSystemInDarkTheme()
    val headerBg = if (isDark) Color(0xFF2B2D31) else Color(0xFFF1F3F5)
    val headerTextColor = MaterialTheme.colorScheme.onSurface

    val initialCols = maxOf(initialTable.headers.size, initialTable.rows.maxOfOrNull { it.size } ?: 1).coerceAtLeast(1)
    val headers = remember {
        mutableStateListOf<String>().apply {
            addAll((0 until initialCols).map { initialTable.headers.getOrElse(it) { "" } })
        }
    }
    val rows = remember {
        mutableStateListOf<SnapshotStateList<String>>().apply {
            val srcRows = if (initialTable.rows.isEmpty()) listOf(emptyList()) else initialTable.rows
            srcRows.forEach { r ->
                val rowList = mutableStateListOf<String>()
                rowList.addAll((0 until initialCols).map { r.getOrElse(it) { "" } })
                add(rowList)
            }
        }
    }
    var selectedRow by remember { mutableStateOf<Int?>(null) }
    var selectedCol by remember { mutableStateOf<Int?>(null) }
    var focusTarget by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.98f)
                .heightIn(max = 600.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                // Header bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(Res.string.hyphen_table_edit),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (onDelete != null) {
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                painter = painterResource(Res.drawable.ic_delete_24dp),
                                contentDescription = stringResource(Res.string.hyphen_table_delete),
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                // Grid scroll states
                val hScrollState = rememberScrollState()
                val vScrollState = rememberScrollState()
                val coroutineScope = androidx.compose.runtime.rememberCoroutineScope()

                // Table dimension controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            val targetCol = TableEditOperations.getAddColumnIndex(selectedCol, headers.size)
                            val targetRow = selectedRow ?: -1
                            headers.add(targetCol, "")
                            rows.forEach { row ->
                                while (row.size < targetCol) {
                                    row.add("")
                                }
                                row.add(targetCol, "")
                            }
                            selectedRow = targetRow
                            selectedCol = targetCol
                            focusTarget = Pair(targetRow, targetCol)
                            if (targetCol == headers.size - 1) {
                                coroutineScope.launch {
                                    // Wait for recomposition/layout then scroll to end
                                    delay(50)
                                    hScrollState.animateScrollTo(hScrollState.maxValue)
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            painter = painterResource(Res.drawable.ic_table_col_add),
                            contentDescription = stringResource(Res.string.hyphen_table_add_col),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    FilledTonalButton(
                        onClick = {
                            val targetCol = TableEditOperations.getRemoveColumnIndex(selectedCol, headers.size)
                            if (targetCol != null) {
                                headers.removeAt(targetCol)
                                rows.forEach { row ->
                                    if (targetCol < row.size) {
                                        row.removeAt(targetCol)
                                    }
                                }
                                selectedCol = when {
                                    headers.isEmpty() -> null
                                    targetCol < headers.size -> targetCol
                                    else -> headers.lastIndex
                                }
                            }
                        },
                        enabled = TableEditOperations.getRemoveColumnIndex(selectedCol, headers.size) != null,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            painter = painterResource(Res.drawable.ic_table_col_remove),
                            contentDescription = stringResource(Res.string.hyphen_table_remove_col),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    FilledTonalButton(
                        onClick = {
                            val targetRow = TableEditOperations.getAddRowIndex(selectedRow, rows.size)
                            val targetCol = (selectedCol ?: 0).coerceIn(0, headers.lastIndex.coerceAtLeast(0))
                            val newRow = mutableStateListOf<String>()
                            newRow.addAll(List(headers.size) { "" })
                            rows.add(targetRow, newRow)
                            selectedRow = targetRow
                            selectedCol = targetCol
                            focusTarget = Pair(targetRow, targetCol)
                            if (targetRow == rows.lastIndex) {
                                coroutineScope.launch {
                                    delay(50)
                                    vScrollState.animateScrollTo(vScrollState.maxValue)
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            painter = painterResource(Res.drawable.ic_table_row_add),
                            contentDescription = stringResource(Res.string.hyphen_table_add_row),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    FilledTonalButton(
                        onClick = {
                            val targetRow = TableEditOperations.getRemoveRowIndex(selectedRow, rows.size)
                            if (targetRow != null) {
                                rows.removeAt(targetRow)
                                selectedRow = when {
                                    rows.isEmpty() -> null
                                    targetRow < rows.size -> targetRow
                                    else -> rows.lastIndex
                                }
                            }
                        },
                        enabled = TableEditOperations.getRemoveRowIndex(selectedRow, rows.size) != null,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            painter = painterResource(Res.drawable.ic_table_row_remove),
                            contentDescription = stringResource(Res.string.hyphen_table_remove_row),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Grid editor
                val isWide = headers.size > 3

                Box(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                        .verticalScroll(vScrollState)
                        .then(if (isWide) Modifier.horizontalScroll(hScrollState) else Modifier)
                        .padding(8.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Headers row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(androidx.compose.foundation.layout.IntrinsicSize.Min)
                        ) {
                            headers.forEachIndexed { colIdx, headerText ->
                                val cellModifier = if (isWide) Modifier.width(120.dp) else Modifier.weight(1f)
                                val isSelected = selectedRow == -1 && selectedCol == colIdx
                                val focusRequester = remember { FocusRequester() }
                                LaunchedEffect(focusTarget) {
                                    if (focusTarget == Pair(-1, colIdx)) {
                                        delay(50)
                                        try {
                                            focusRequester.requestFocus()
                                        } catch (_: Exception) {}
                                        focusTarget = null
                                    }
                                }
                                Box(
                                    modifier = cellModifier
                                        .defaultMinSize(minHeight = 44.dp)
                                        .fillMaxHeight()
                                        .border(
                                            width = if (isSelected) 2.dp else 0.5.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                        )
                                        .background(
                                            if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                            else headerBg
                                        )
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    TableCellTextField(
                                        value = headerText,
                                        onValueChange = { headers[colIdx] = it },
                                        textStyle = TextStyle(
                                            color = headerTextColor,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .focusRequester(focusRequester)
                                            .onFocusChanged { focusState ->
                                                if (focusState.isFocused) {
                                                    selectedRow = -1
                                                    selectedCol = colIdx
                                                }
                                            }
                                    )
                                }
                            }
                        }

                        // Data rows
                        rows.forEachIndexed { rowIdx, rowCells ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(androidx.compose.foundation.layout.IntrinsicSize.Min)
                            ) {
                                headers.indices.forEach { colIdx ->
                                    val cellModifier = if (isWide) Modifier.width(120.dp) else Modifier.weight(1f)
                                    val cellText = rowCells.getOrElse(colIdx) { "" }
                                    val isSelected = selectedRow == rowIdx && selectedCol == colIdx
                                    val focusRequester = remember { FocusRequester() }
                                    LaunchedEffect(focusTarget) {
                                        if (focusTarget == Pair(rowIdx, colIdx)) {
                                            delay(50)
                                            try {
                                                focusRequester.requestFocus()
                                            } catch (_: Exception) {}
                                            focusTarget = null
                                        }
                                    }
                                    Box(
                                        modifier = cellModifier
                                            .defaultMinSize(minHeight = 44.dp)
                                            .fillMaxHeight()
                                            .border(
                                                width = if (isSelected) 2.dp else 0.5.dp,
                                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                            )
                                            .background(
                                                if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                                                else MaterialTheme.colorScheme.surface
                                            )
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        TableCellTextField(
                                            value = cellText,
                                            onValueChange = { newVal ->
                                                while (rowCells.size <= colIdx) {
                                                    rowCells.add("")
                                                }
                                                rowCells[colIdx] = newVal
                                            },
                                            textStyle = TextStyle(
                                                color = MaterialTheme.colorScheme.onSurface,
                                                fontSize = 13.sp
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .focusRequester(focusRequester)
                                                .onFocusChanged { focusState ->
                                                    if (focusState.isFocused) {
                                                        selectedRow = rowIdx
                                                        selectedCol = colIdx
                                                    }
                                                }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Action buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = stringResource(Res.string.hyphen_cancel),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(onClick = {
                        val resultHeaders = headers.toList()
                        val resultRows = rows.map { it.toList() }
                        onConfirm(TableData(headers = resultHeaders, rows = resultRows))
                    }) {
                        Text(stringResource(Res.string.hyphen_ok), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun TableCellTextField(
    value: String,
    onValueChange: (String) -> Unit,
    textStyle: TextStyle,
    modifier: Modifier = Modifier,
) {
    val textFieldState = rememberTextFieldState(initialText = value)
    val latestValue by rememberUpdatedState(value)
    val latestOnValueChange by rememberUpdatedState(onValueChange)

    LaunchedEffect(value) {
        if (textFieldState.text.toString() != value) {
            textFieldState.setTextAndPlaceCursorAtEnd(value)
        }
    }
    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }.collect { current ->
            if (current != latestValue) {
                latestOnValueChange(current)
            }
        }
    }

    BasicTextField(
        state = textFieldState,
        textStyle = textStyle,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        lineLimits = TextFieldLineLimits.MultiLine(),
        modifier = modifier
    )
}
