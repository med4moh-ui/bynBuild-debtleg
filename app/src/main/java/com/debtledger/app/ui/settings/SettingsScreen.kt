package com.debtledger.app.ui.settings

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.debtledger.app.R
import com.debtledger.app.data.local.CustomPage
import com.debtledger.app.data.local.Language
import com.debtledger.app.data.local.MessageTemplate
import com.debtledger.app.data.local.QuickChip
import com.debtledger.app.data.local.ThemeMode
import com.debtledger.app.ui.components.AppButton
import com.debtledger.app.ui.components.ButtonKind
import com.debtledger.app.ui.components.CenterDialog
import com.debtledger.app.ui.components.ConfirmDialog
import com.debtledger.app.ui.components.ReorderList
import com.debtledger.app.ui.forms.AppTextField
import com.debtledger.app.ui.forms.DropdownField
import com.debtledger.app.ui.theme.AppShapes
import com.debtledger.app.ui.theme.AppTheme
import com.debtledger.app.ui.theme.Dimens
import com.debtledger.app.ui.theme.Spacing
import com.debtledger.app.ui.util.ImageStore
import com.debtledger.app.ui.util.formatAmount
import com.debtledger.app.ui.util.parseNumber
import com.debtledger.app.ui.util.plainNumber
import java.io.File
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.rememberCoroutineScope

private enum class Section(val title: Int, val icon: ImageVector) {
    BALANCE(R.string.set_balance, Icons.Rounded.AccountBalance),
    GENERAL(R.string.set_general, Icons.Rounded.Palette),
    PAGES(R.string.set_pages, Icons.Rounded.ViewCarousel),
    CHIPS(R.string.set_chips, Icons.Rounded.Tune),
    CURRENCIES(R.string.set_currencies, Icons.Rounded.CurrencyExchange),
    MESSAGES(R.string.set_messages, Icons.Rounded.Chat),
    INVENTORY(R.string.set_inventory, Icons.Rounded.Inventory2),
    BACKUP(R.string.set_backup, Icons.Rounded.Backup),
    EXPORT(R.string.set_export, Icons.Rounded.Share),
    IMPORT(R.string.set_import, Icons.Rounded.FileUpload),
    NOTIFICATIONS(R.string.set_notifications, Icons.Rounded.Notifications),
    LOCK(R.string.set_lock, Icons.Rounded.Lock),
    ADMIN(R.string.set_admin, Icons.Rounded.RestartAlt),
}

@Composable
private fun Card(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = AppShapes.Card, color = MaterialTheme.colorScheme.surface, shadowElevation = Dimens.elevation) {
        content()
    }
}

@Composable
private fun InputDialog(title: String, label: String, initial: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(initial) }
    CenterDialog(title, onDismiss) {
        AppTextField(text, { text = it }, label, Modifier.fillMaxWidth())
        AppButton(stringResource(R.string.save), { onConfirm(text); onDismiss() }, Modifier.fillMaxWidth())
    }
}

@Composable
fun SettingsScreen(vm: SettingsViewModel = hiltViewModel()) {
    var sectionName by rememberSaveable { mutableStateOf<String?>(null) }
    val section = sectionName?.let { Section.valueOf(it) }
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(context.getString(it)) } }
    BackHandler(enabled = section != null) { sectionName = null }

    Box(Modifier.fillMaxSize()) {
        if (section == null) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Dimens.screenMargin),
                verticalArrangement = Arrangement.spacedBy(Dimens.cardGap),
            ) {
                Text(stringResource(R.string.tab_settings), style = MaterialTheme.typography.headlineMedium)
                Card {
                    Column {
                        Section.entries.forEachIndexed { i, s ->
                            Row(
                                Modifier.fillMaxWidth().clickable { sectionName = s.name }.padding(Dimens.cardPadding),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(s.icon, null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(Spacing.md))
                                Text(stringResource(s.title), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (i < Section.entries.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 0.5.dp)
                        }
                    }
                }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.sm, vertical = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { sectionName = null }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back)) }
                    Text(stringResource(section.title), style = MaterialTheme.typography.titleLarge)
                }
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Dimens.screenMargin),
                    verticalArrangement = Arrangement.spacedBy(Dimens.cardGap),
                ) {
                    when (section) {
                        Section.BALANCE -> BalanceSection(vm)
                        Section.GENERAL -> GeneralSection(vm)
                        Section.PAGES -> PagesSection(vm)
                        Section.CHIPS -> ChipsSection(vm)
                        Section.CURRENCIES -> CurrenciesSection(vm)
                        Section.MESSAGES -> MessagesSection(vm)
                        Section.INVENTORY -> InventorySection(vm)
                        Section.BACKUP -> BackupSection()
                        Section.EXPORT -> ExportSection()
                        Section.IMPORT -> ImportSection()
                        Section.NOTIFICATIONS -> NotificationsSection()
                        Section.LOCK -> LockSection()
                        Section.ADMIN -> AdminSection(vm)
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(Spacing.lg))
    }
}

@Composable
private fun BalanceSection(vm: SettingsViewModel) {
    val balances by vm.balances.collectAsStateWithLifecycle()
    val colors = AppTheme.colors
    Card {
        Column {
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).padding(Spacing.md)) {
                val c = MaterialTheme.colorScheme.onSurfaceVariant
                Text(stringResource(R.string.col_currency), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = c)
                Text(stringResource(R.string.col_receivable), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = c)
                Text(stringResource(R.string.col_payable), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = c)
                Text(stringResource(R.string.col_net), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = c)
            }
            if (balances.isEmpty()) {
                Text(stringResource(R.string.stats_empty), Modifier.padding(Dimens.cardPadding), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            balances.forEach { b ->
                val net = b.receivable - b.payable
                Row(Modifier.fillMaxWidth().padding(Spacing.md)) {
                    Text(b.currency, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                    Text(formatAmount(b.receivable), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = colors.credit)
                    Text(formatAmount(b.payable), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = colors.debt)
                    Text(formatAmount(abs(net)), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = if (net >= 0) colors.credit else colors.debt)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 0.5.dp)
            }
        }
    }
}

private val accentPresets = listOf("#059669", "#2563EB", "#7C3AED", "#DB2777", "#EA580C", "#0F172A")

@Composable
private fun GeneralSection(vm: SettingsViewModel) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var name by remember(s.shopName) { mutableStateOf(s.shopName) }
    var phone by remember(s.shopPhone) { mutableStateOf(s.shopPhone.orEmpty()) }
    var email by remember(s.shopEmail) { mutableStateOf(s.shopEmail.orEmpty()) }
    var fontScale by remember(s.fontScale) { mutableFloatStateOf(s.fontScale) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val path = withContext(Dispatchers.IO) { ImageStore.importUri(context, uri) }
            if (path != null) vm.update { it.copy(shopLogoPath = path) }
        }
    }
    val widgets = s.dashboardWidgets.split(",").toSet()
    val widgetOptions = listOf(
        "TOTALS" to R.string.w_totals, "QUICK_ACTIONS" to R.string.w_quick, "DEBT_STAT" to R.string.w_debt,
        "PAYMENT_STAT" to R.string.w_payment, "RECENT" to R.string.w_recent,
    )

    Card {
        Column(Modifier.padding(Dimens.cardPadding), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            AppTextField(name, { name = it }, stringResource(R.string.field_shop_name), Modifier.fillMaxWidth())
            AppTextField(phone, { phone = it }, stringResource(R.string.field_shop_phone), Modifier.fillMaxWidth(), KeyboardType.Phone)
            AppTextField(email, { email = it }, stringResource(R.string.field_shop_email), Modifier.fillMaxWidth(), KeyboardType.Email)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                s.shopLogoPath?.let {
                    AsyncImage(File(it), null, Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop)
                }
                AppButton(
                    stringResource(R.string.logo_pick),
                    { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    Modifier.weight(1f), ButtonKind.Outline,
                )
            }
            AppButton(
                stringResource(R.string.save),
                { vm.update { it.copy(shopName = name.trim(), shopPhone = phone.trim().ifBlank { null }, shopEmail = email.trim().ifBlank { null }) } },
                Modifier.fillMaxWidth(),
            )
        }
    }
    Card {
        Column(Modifier.padding(Dimens.cardPadding), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Text(stringResource(R.string.base_currency_note, s.baseCurrency), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            DropdownField(
                stringResource(R.string.field_language),
                stringResource(if (s.language == Language.AR) R.string.lang_ar else R.string.lang_en),
                listOf(Language.AR.name to stringResource(R.string.lang_ar), Language.EN.name to stringResource(R.string.lang_en)),
                { v -> vm.update { it.copy(language = Language.valueOf(v)) } }, Modifier.fillMaxWidth(),
            )
            val themeLabels = mapOf(
                ThemeMode.LIGHT to stringResource(R.string.theme_light),
                ThemeMode.DARK to stringResource(R.string.theme_dark),
                ThemeMode.SYSTEM to stringResource(R.string.theme_system),
            )
            DropdownField(
                stringResource(R.string.field_theme), themeLabels.getValue(s.themeMode),
                themeLabels.map { it.key.name to it.value },
                { v -> vm.update { it.copy(themeMode = ThemeMode.valueOf(v)) } }, Modifier.fillMaxWidth(),
            )
            Text(stringResource(R.string.field_font_scale) + ": " + formatAmount(fontScale.toDouble()), style = MaterialTheme.typography.labelLarge)
            Slider(
                value = fontScale, onValueChange = { fontScale = it },
                onValueChangeFinished = { vm.update { it.copy(fontScale = fontScale) } },
                valueRange = 0.85f..1.3f,
            )
            Text(stringResource(R.string.field_accent), style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                accentPresets.forEach { hex ->
                    val selected = s.accentColor.equals(hex, true)
                    Box(
                        Modifier.size(32.dp).clip(CircleShape).background(Color(android.graphics.Color.parseColor(hex)))
                            .then(if (selected) Modifier.padding(2.dp) else Modifier)
                            .clickable { vm.update { it.copy(accentColor = hex) } },
                    ) {
                        if (selected) Box(Modifier.fillMaxSize().padding(10.dp).clip(CircleShape).background(Color.White))
                    }
                }
            }
            DropdownField(
                stringResource(R.string.field_invoice), stringResource(R.string.invoice_n, s.invoiceTemplate),
                (1..3).map { it.toString() to context.getString(R.string.invoice_n, it) },
                { v -> vm.update { it.copy(invoiceTemplate = v.toInt()) } }, Modifier.fillMaxWidth(),
            )
        }
    }
    Card {
        Column(Modifier.padding(Dimens.cardPadding)) {
            Text(stringResource(R.string.dashboard_custom), style = MaterialTheme.typography.titleMedium)
            widgetOptions.forEach { (key, label) ->
                Row(Modifier.fillMaxWidth().clickable {
                    val next = if (key in widgets) widgets - key else widgets + key
                    val ordered = widgetOptions.map { it.first }.filter { it in next }
                    vm.update { it.copy(dashboardWidgets = ordered.joinToString(",")) }
                }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = key in widgets, onCheckedChange = null, modifier = Modifier.padding(Spacing.sm))
                    Text(stringResource(label), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun PagesSection(vm: SettingsViewModel) {
    val pages by vm.pages.collectAsStateWithLifecycle()
    val parties by vm.parties.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<CustomPage?>(null) }
    var moving by remember { mutableStateOf<CustomPage?>(null) }
    var deleting by remember { mutableStateOf<CustomPage?>(null) }

    Text(stringResource(R.string.drag_hint), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Card {
        ReorderList(pages, { it.id }, 56.dp, { vm.reorderPages(it.map { p -> p.id }) }) { page, handle ->
            Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.DragHandle, null, handle.padding(Spacing.sm), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(page.title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                if (page.isDefault) {
                    Text(stringResource(R.string.default_badge), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    IconButton(onClick = { renaming = page }) { Icon(Icons.Rounded.Edit, stringResource(R.string.page_rename)) }
                    IconButton(onClick = { moving = page }) { Icon(Icons.Rounded.Groups, stringResource(R.string.page_move)) }
                    IconButton(onClick = { deleting = page }) { Icon(Icons.Rounded.Delete, stringResource(R.string.delete), tint = AppTheme.colors.debt) }
                }
            }
        }
    }
    AppButton(stringResource(R.string.page_add), { adding = true }, Modifier.fillMaxWidth(), icon = Icons.Rounded.Add)

    if (adding) InputDialog(stringResource(R.string.page_add), stringResource(R.string.page_name), "", { vm.addPage(it) }, { adding = false })
    renaming?.let { p -> InputDialog(stringResource(R.string.page_rename), stringResource(R.string.page_name), p.title, { vm.renamePage(p.id, it) }, { renaming = null }) }
    deleting?.let { p ->
        ConfirmDialog(
            stringResource(R.string.delete_confirm_title), stringResource(R.string.delete_page_msg),
            stringResource(R.string.delete), stringResource(R.string.cancel),
            { vm.deletePage(p.id); deleting = null }, { deleting = null }, destructive = true,
        )
    }
    moving?.let { p ->
        val previous = parties.filter { it.pageId == p.id }.map { it.id }.toSet()
        var selected by remember(p.id) { mutableStateOf(previous) }
        CenterDialog(stringResource(R.string.page_move) + ": " + p.title, { moving = null }) {
            parties.forEach { party ->
                Row(
                    Modifier.fillMaxWidth().clickable { selected = if (party.id in selected) selected - party.id else selected + party.id },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(party.id in selected, null, Modifier.padding(Spacing.sm))
                    Text(party.name, style = MaterialTheme.typography.bodyMedium)
                }
            }
            AppButton(stringResource(R.string.save), { vm.setPageMembers(p.id, selected, previous); moving = null }, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun ChipsSection(vm: SettingsViewModel) {
    val chips by vm.chips.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<QuickChip?>(null) }
    Text(stringResource(R.string.drag_hint), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Card {
        ReorderList(chips, { it.id }, 56.dp, { vm.reorderChips(it) }) { chip, handle ->
            Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.DragHandle, null, handle.padding(Spacing.sm), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(chip.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = { renaming = chip }) { Icon(Icons.Rounded.Edit, stringResource(R.string.edit)) }
                IconButton(onClick = { vm.deleteChip(chip) }) { Icon(Icons.Rounded.Delete, stringResource(R.string.delete), tint = AppTheme.colors.debt) }
            }
        }
    }
    AppButton(stringResource(R.string.chip_add), { adding = true }, Modifier.fillMaxWidth(), icon = Icons.Rounded.Add)
    if (adding) InputDialog(stringResource(R.string.chip_add), stringResource(R.string.chip_label), "", { vm.addChip(it) }, { adding = false })
    renaming?.let { c -> InputDialog(stringResource(R.string.edit), stringResource(R.string.chip_label), c.label, { vm.renameChip(c, it) }, { renaming = null }) }
}

@Composable
private fun CurrenciesSection(vm: SettingsViewModel) {
    val currencies by vm.currencies.collectAsStateWithLifecycle()
    val rates by vm.rates.collectAsStateWithLifecycle()
    val base by vm.settings.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<String?>(null) }

    Card {
        Column {
            currencies.forEachIndexed { i, c ->
                Row(Modifier.fillMaxWidth().padding(horizontal = Dimens.cardPadding, vertical = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(c.name + " (" + c.code + ")", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            if (c.code == base.baseCurrency) stringResource(R.string.cur_base)
                            else "1 " + c.code + " = " + (rates[c.code]?.let { formatAmount(it) } ?: "?") + " " + base.baseCurrency,
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (c.code != base.baseCurrency) {
                        IconButton(onClick = { editing = c.code }) { Icon(Icons.Rounded.Edit, stringResource(R.string.cur_edit_rate)) }
                        IconButton(onClick = { deleting = c.code }) { Icon(Icons.Rounded.Delete, stringResource(R.string.delete), tint = AppTheme.colors.debt) }
                    }
                }
                if (i < currencies.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 0.5.dp)
            }
        }
    }
    AppButton(stringResource(R.string.cur_add), { adding = true }, Modifier.fillMaxWidth(), icon = Icons.Rounded.Add)

    if (adding) {
        var code by remember { mutableStateOf("") }
        var name by remember { mutableStateOf("") }
        var symbol by remember { mutableStateOf("") }
        var rate by remember { mutableStateOf("") }
        CenterDialog(stringResource(R.string.cur_add), { adding = false }) {
            AppTextField(code, { code = it }, stringResource(R.string.cur_code), Modifier.fillMaxWidth())
            AppTextField(name, { name = it }, stringResource(R.string.cur_name), Modifier.fillMaxWidth())
            AppTextField(symbol, { symbol = it }, stringResource(R.string.cur_symbol), Modifier.fillMaxWidth())
            AppTextField(rate, { rate = it }, stringResource(R.string.cur_rate, base.baseCurrency), Modifier.fillMaxWidth(), KeyboardType.Decimal)
            AppButton(stringResource(R.string.save), { vm.addCurrency(code, name, symbol, parseNumber(rate)); adding = false }, Modifier.fillMaxWidth())
        }
    }
    editing?.let { code ->
        InputDialog(
            stringResource(R.string.cur_edit_rate) + ": " + code, stringResource(R.string.cur_rate, base.baseCurrency),
            rates[code]?.let(::plainNumber).orEmpty(), { vm.updateRate(code, parseNumber(it)) }, { editing = null },
        )
    }
    deleting?.let { code ->
        ConfirmDialog(
            stringResource(R.string.delete_confirm_title), stringResource(R.string.delete_currency_msg, code),
            stringResource(R.string.delete), stringResource(R.string.cancel),
            { vm.deleteCurrency(code); deleting = null }, { deleting = null }, destructive = true,
        )
    }
}

@Composable
private fun MessagesSection(vm: SettingsViewModel) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val templates by vm.templates.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<MessageTemplate?>(null) }
    var isNew by remember { mutableStateOf(false) }

    Card {
        Row(Modifier.fillMaxWidth().padding(Dimens.cardPadding), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.msg_enable), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Switch(s.autoMessageEnabled, { v -> vm.update { it.copy(autoMessageEnabled = v) } })
        }
    }
    Text(stringResource(R.string.msg_hint), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    templates.forEach { t ->
        Card {
            Row(Modifier.fillMaxWidth().padding(Dimens.cardPadding), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(t.title, style = MaterialTheme.typography.titleMedium)
                    Text(t.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3)
                }
                IconButton(onClick = { editing = t; isNew = false }) { Icon(Icons.Rounded.Edit, stringResource(R.string.edit)) }
                IconButton(onClick = { vm.deleteTemplate(t) }) { Icon(Icons.Rounded.Delete, stringResource(R.string.delete), tint = AppTheme.colors.debt) }
            }
        }
    }
    AppButton(stringResource(R.string.msg_add), { editing = MessageTemplate(title = "", body = ""); isNew = true }, Modifier.fillMaxWidth(), icon = Icons.Rounded.Add)

    editing?.let { t ->
        var title by remember(t) { mutableStateOf(t.title) }
        var body by remember(t) { mutableStateOf(t.body) }
        CenterDialog(stringResource(if (isNew) R.string.msg_add else R.string.edit), { editing = null }) {
            AppTextField(title, { title = it }, stringResource(R.string.msg_title), Modifier.fillMaxWidth())
            AppTextField(body, { body = it }, stringResource(R.string.msg_body), Modifier.fillMaxWidth(), singleLine = false)
            AppButton(stringResource(R.string.save), { vm.saveTemplate(t.copy(title = title.trim(), body = body.trim())); editing = null }, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun InventorySection(vm: SettingsViewModel) {
    val totals by vm.invTotals.collectAsStateWithLifecycle()
    val snapshots by vm.snapshots.collectAsStateWithLifecycle()
    val cur by vm.settings.collectAsStateWithLifecycle()
    var cash by remember { mutableStateOf("") }
    var goods by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val cashV = parseNumber(cash) ?: 0.0
    val goodsV = parseNumber(goods) ?: 0.0
    val diff = vm.difference(cashV, goodsV)
    val colors = AppTheme.colors
    val code = cur.baseCurrency

    Card {
        Column(Modifier.padding(Dimens.cardPadding), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            AppTextField(cash, { cash = it }, stringResource(R.string.inv_cash), Modifier.fillMaxWidth(), KeyboardType.Decimal)
            AppTextField(goods, { goods = it }, stringResource(R.string.inv_goods), Modifier.fillMaxWidth(), KeyboardType.Decimal)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.inv_recv), style = MaterialTheme.typography.bodyMedium)
                Text(formatAmount(totals.receivables) + " " + code, style = MaterialTheme.typography.labelLarge, color = colors.credit)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.inv_pay), style = MaterialTheme.typography.bodyMedium)
                Text(formatAmount(totals.payables) + " " + code, style = MaterialTheme.typography.labelLarge, color = colors.debt)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 0.5.dp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.inv_diff), style = MaterialTheme.typography.titleMedium)
                Text(formatAmount(diff) + " " + code, style = MaterialTheme.typography.titleMedium, color = if (diff >= 0) colors.credit else colors.debt)
            }
            AppTextField(note, { note = it }, stringResource(R.string.inv_note), Modifier.fillMaxWidth())
            AppButton(stringResource(R.string.inv_save), { vm.saveSnapshot(cashV, goodsV, note); cash = ""; goods = ""; note = "" }, Modifier.fillMaxWidth())
        }
    }
    if (snapshots.isNotEmpty()) {
        Text(stringResource(R.string.inv_history), style = MaterialTheme.typography.titleMedium)
        snapshots.forEach { snap ->
            Card {
                Row(Modifier.fillMaxWidth().padding(Dimens.cardPadding), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(snap.snapshotDate.toString(), style = MaterialTheme.typography.labelLarge)
                        Text(
                            stringResource(R.string.inv_diff) + ": " + formatAmount(snap.difference) + " " + code,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (snap.difference >= 0) colors.credit else colors.debt,
                        )
                        snap.note?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    IconButton(onClick = { vm.deleteSnapshot(snap) }) { Icon(Icons.Rounded.Delete, stringResource(R.string.delete), tint = colors.debt) }
                }
            }
        }
    }
}

@Composable
private fun AdminSection(vm: SettingsViewModel) {
    var confirm by remember { mutableStateOf(false) }
    Card {
        Column(Modifier.padding(Dimens.cardPadding), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Text(stringResource(R.string.admin_reset_msg), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            AppButton(stringResource(R.string.admin_reset), { confirm = true }, Modifier.fillMaxWidth(), ButtonKind.Debt, Icons.Rounded.RestartAlt)
        }
    }
    if (confirm) {
        ConfirmDialog(
            stringResource(R.string.delete_confirm_title), stringResource(R.string.admin_reset_msg),
            stringResource(R.string.admin_reset), stringResource(R.string.cancel),
            { vm.resetAll(); confirm = false }, { confirm = false }, destructive = true,
        )
    }
}
