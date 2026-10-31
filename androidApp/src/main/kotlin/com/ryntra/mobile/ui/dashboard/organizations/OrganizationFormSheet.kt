package com.ryntra.mobile.ui.dashboard.organizations

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.composables.icons.lucide.AtSign
import com.composables.icons.lucide.FileText
import com.composables.icons.lucide.ImagePlus
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Trash2
import com.composables.icons.lucide.UsersRound
import com.ryntra.mobile.R
import com.ryntra.mobile.media.ImageUploadReader
import com.ryntra.mobile.ui.components.ModalBottomSheet
import com.ryntra.mobile.ui.components.RyntraPrimaryButton
import com.ryntra.mobile.ui.components.RyntraSecondaryButton
import com.ryntra.mobile.ui.components.RyntraTextField
import com.ryntra.mobile.ui.theme.RyntraDesign
import com.ryntra.shared.model.Organization
import com.ryntra.shared.model.OrganizationEdit
import com.ryntra.shared.model.OrganizationFieldProblem
import com.ryntra.shared.model.OrganizationRules
import com.ryntra.shared.model.ProjectFileUpload
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the form hands back on save. A new [icon] replaces the old one; [removeIcon] clears it. */
data class OrganizationFormResult(
    val name: String,
    val slug: String,
    val summary: String,
    val icon: ProjectFileUpload?,
    val removeIcon: Boolean,
)

/**
 * Creating and editing an organization share this sheet. With no [organization] it
 * creates: the URL follows the name, as on the website, until the user edits it, and
 * there is no icon yet because labrinth only takes one for an existing organization.
 */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun OrganizationFormSheet(
    organization: Organization?,
    isSaving: Boolean,
    errorMessage: String?,
    onSave: (OrganizationFormResult) -> Unit,
    onDismiss: () -> Unit,
    footnote: String? = null,
) {
    val isCreating = organization == null
    var name by rememberSaveable { mutableStateOf(organization?.name.orEmpty()) }
    var slug by rememberSaveable { mutableStateOf(organization?.slug.orEmpty()) }
    var isSlugEdited by rememberSaveable { mutableStateOf(!isCreating) }
    var summary by rememberSaveable { mutableStateOf(organization?.description.orEmpty()) }
    var icon by remember { mutableStateOf<ProjectFileUpload?>(null) }
    var removeIcon by rememberSaveable { mutableStateOf(false) }
    var iconProblem by remember { mutableStateOf<String?>(null) }
    var hasTriedSaving by rememberSaveable { mutableStateOf(false) }
    val problems = OrganizationRules.problems(name, slug, summary)
    val shownProblems = if (hasTriedSaving) problems else problems.onlyTyped(name, slug, summary)
    val hasChanges = organization == null || icon != null || removeIcon ||
        !OrganizationEdit.between(organization, name, slug, summary).isEmpty

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val unreadable = stringResource(R.string.organizations_error_icon_read)
    val notImage = stringResource(R.string.organizations_error_icon_type)
    val tooLarge = stringResource(R.string.organizations_error_icon_size)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val upload = withContext(Dispatchers.IO) {
                ImageUploadReader.read(context, uri, fallbackName = "icon.png", maxBytes = OrganizationRules.ICON_BYTES)
            }
            iconProblem = when {
                upload == null -> unreadable
                else -> when (OrganizationRules.iconProblem(upload)) {
                    OrganizationFieldProblem.IconNotImage -> notImage
                    OrganizationFieldProblem.IconTooLarge -> tooLarge
                    else -> null
                }
            }
            if (iconProblem == null) {
                icon = upload
                removeIcon = false
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isSaving) onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
        ) {
            Text(
                text = stringResource(if (isCreating) R.string.organizations_create_title else R.string.organizations_edit_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            if (organization != null) {
                IconEditor(
                    organization = organization,
                    pendingIcon = icon,
                    isRemoved = removeIcon,
                    problem = iconProblem,
                    enabled = !isSaving,
                    onPick = { picker.launch(arrayOf("image/png", "image/jpeg", "image/webp", "image/gif")) },
                    onRemove = {
                        icon = null
                        removeIcon = true
                        iconProblem = null
                    },
                )
            }
            FormField(problem = OrganizationFieldProblem.Name.takeIf { it in shownProblems }) {
                RyntraTextField(
                    value = name,
                    onValueChange = { value ->
                        name = value
                        if (!isSlugEdited) slug = OrganizationRules.slugFromName(value)
                    },
                    placeholder = stringResource(R.string.organizations_field_name),
                    label = stringResource(R.string.organizations_field_name),
                    leadingIcon = Lucide.UsersRound,
                    leadingIconDescription = null,
                    enabled = !isSaving,
                    isError = OrganizationFieldProblem.Name in shownProblems,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            FormField(
                problem = OrganizationFieldProblem.Slug.takeIf { it in shownProblems },
                hint = stringResource(R.string.organizations_url_preview, slug.trim().ifEmpty { "…" }),
            ) {
                RyntraTextField(
                    value = slug,
                    onValueChange = { value ->
                        slug = value.trim()
                        isSlugEdited = true
                    },
                    placeholder = stringResource(R.string.organizations_field_url),
                    label = stringResource(R.string.organizations_field_url),
                    leadingIcon = Lucide.AtSign,
                    leadingIconDescription = null,
                    enabled = !isSaving,
                    isError = OrganizationFieldProblem.Slug in shownProblems,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            FormField(
                problem = OrganizationFieldProblem.Summary.takeIf { it in shownProblems },
                hint = stringResource(R.string.organizations_field_summary_hint),
            ) {
                RyntraTextField(
                    value = summary,
                    onValueChange = { summary = it.take(OrganizationRules.SUMMARY_LENGTH.last) },
                    placeholder = stringResource(R.string.organizations_field_summary),
                    label = stringResource(R.string.organizations_field_summary),
                    leadingIcon = Lucide.FileText,
                    leadingIconDescription = null,
                    enabled = !isSaving,
                    singleLine = false,
                    minLines = 3,
                    isError = OrganizationFieldProblem.Summary in shownProblems,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            footnote?.let {
                Text(it, color = RyntraDesign.colors.labelSecondary, style = MaterialTheme.typography.bodySmall)
            }
            errorMessage?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            RyntraPrimaryButton(
                text = stringResource(if (isCreating) R.string.organizations_create_action else R.string.organizations_save),
                icon = if (isCreating) Lucide.UsersRound else Lucide.FileText,
                onClick = {
                    hasTriedSaving = true
                    if (problems.isEmpty()) {
                        onSave(OrganizationFormResult(name.trim(), slug.trim(), summary.trim(), icon, removeIcon))
                    }
                },
                enabled = hasChanges,
                isLoading = isSaving,
            )
        }
    }
}

// Before the first save, a field is only flagged once something has been typed into it.
private fun List<OrganizationFieldProblem>.onlyTyped(
    name: String,
    slug: String,
    summary: String,
): List<OrganizationFieldProblem> = filter { problem ->
    when (problem) {
        OrganizationFieldProblem.Name -> name.isNotEmpty()
        OrganizationFieldProblem.Slug -> slug.isNotEmpty()
        OrganizationFieldProblem.Summary -> summary.isNotEmpty()
        else -> true
    }
}

@Composable
private fun FormField(
    problem: OrganizationFieldProblem?,
    hint: String? = null,
    field: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        field()
        val message = when (problem) {
            OrganizationFieldProblem.Name -> stringResource(R.string.organizations_error_name)
            OrganizationFieldProblem.Slug -> stringResource(R.string.organizations_error_slug)
            OrganizationFieldProblem.Summary -> stringResource(R.string.organizations_error_summary)
            else -> null
        }
        (message ?: hint)?.let {
            Text(
                text = it,
                color = if (message != null) MaterialTheme.colorScheme.error else RyntraDesign.colors.labelSecondary,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun IconEditor(
    organization: Organization,
    pendingIcon: ProjectFileUpload?,
    isRemoved: Boolean,
    problem: String?,
    enabled: Boolean,
    onPick: () -> Unit,
    onRemove: () -> Unit,
) {
    val shownUrl = organization.iconUrl.takeUnless { isRemoved }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            if (pendingIcon != null) {
                AsyncImage(
                    model = pendingIcon.bytes,
                    contentDescription = null,
                    modifier = Modifier.size(64.dp).organizationIconShape(),
                )
            } else {
                OrganizationIcon(shownUrl, organization.name, Modifier.size(64.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                RyntraSecondaryButton(
                    text = stringResource(R.string.organizations_icon_change),
                    icon = Lucide.ImagePlus,
                    onClick = onPick,
                    enabled = enabled,
                )
                if (pendingIcon != null || shownUrl != null) {
                    RyntraSecondaryButton(
                        text = stringResource(R.string.organizations_icon_remove),
                        icon = Lucide.Trash2,
                        onClick = onRemove,
                        enabled = enabled,
                        isDestructive = true,
                    )
                }
            }
        }
        problem?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}
