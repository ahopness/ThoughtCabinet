package dev.lucasangelo.thoughtcabinet.ui.screen.edit

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavController
import dev.lucasangelo.thoughtcabinet.MainApplication
import dev.lucasangelo.thoughtcabinet.R
import dev.lucasangelo.thoughtcabinet.ui.component.DeleteConfirmationDialog
import dev.lucasangelo.thoughtcabinet.ui.component.PagerScaffold
import dev.lucasangelo.thoughtcabinet.ui.component.PagerScaffoldContent
import dev.lucasangelo.thoughtcabinet.ui.component.PersonaProfilePicture
import dev.lucasangelo.thoughtcabinet.util.adaptToTheme
import dev.lucasangelo.thoughtcabinet.viewmodel.EditPersonaViewModel
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
data class EditPersonaRoute(val personaId: Long?)

// NOTE: Palette from https://lospec.com/palette-list/hept32
val PersonaColorPalette = listOf(
    Color(0xFF000000),
    Color(0xFF6C6C6C),
    Color(0xFF9D9D9D),
    Color(0xFFCFCFCF),
    Color(0xFF180D2F),
    Color(0xFF353658),
    Color(0xFF5EE9E9),
    Color(0xFF2890DC),
    Color(0xFF1831A7),
    Color(0xFF053239),
    Color(0xFF005F41),
    Color(0xFF08B23B),
    Color(0xFF47F641),
    Color(0xFFE8FF75),
    Color(0xFFFBBE82),
    Color(0xFFDE9751),
    Color(0xFFB66831),
    Color(0xFF8A4926),
    Color(0xFF461C14),
    Color(0xFF1E090D),
    Color(0xFF720D0D),
    Color(0xFF813704),
    Color(0xFFDA2424),
    Color(0xFFEF6E10),
    Color(0xFFECAB11),
    Color(0xFFECE910),
    Color(0xFFF78D8D),
    Color(0xFFF94E6D),
    Color(0xFFC12458),
    Color(0xFF841252),
    Color(0xFF3D083B),
)

@Composable
fun EditPersonaScreen(
    personaId: Long?,
    rootNavController: NavController,
    rootShowSnackbar: (String) -> Unit,
) {
    val context = LocalContext.current

    val application = context.applicationContext as MainApplication
    val database = application.database
    val viewModel: EditPersonaViewModel = viewModel(
        factory = viewModelFactory {
            initializer { EditPersonaViewModel(application.repository, application) }
        }
    )

    LaunchedEffect(personaId) {
        viewModel.fetchPersona(personaId)
    }

    val animatedPersonaColorTheme by animateColorAsState(viewModel.personaColorTheme.adaptToTheme())
    PagerScaffold(
        title =
            if (viewModel.persona != null)
                stringResource(R.string.edit_your_persona)
            else
                stringResource(R.string.create_a_persona),
        backgroundColor = animatedPersonaColorTheme,
        onGoBackRequest = { rootNavController.popBackStack() },
        pageCount = 1,
    ) { pagerState, page, offsetDistance, onNextPageRequested ->
        listOf<@Composable () -> Unit>(
            {
                EditPersonaContent(
                    pageOffsetDistance = offsetDistance,
                    viewModel,
                    rootShowSnackbar,
                    rootNavController
                )
            },
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.cleanupProfilePicDrafts()
        }
    }
}

@Composable
fun EditPersonaContent(
    pageOffsetDistance: Float,
    viewModel: EditPersonaViewModel,
    rootShowSnackbar: (String) -> Unit,
    rootNavController: NavController,
) {
    PagerScaffoldContent(pageOffsetDistance) {
        EditPersonaProfilePicture(
            viewModel,
            onNotifyError = rootShowSnackbar
        )

        EditPersonaColorPicker(
            viewModel
        )

        EditPersonaTextFields(
            viewModel
        )

        EditPersonaFinishButton(
            viewModel,
            rootShowSnackbar,
            rootNavController
        )
    }
}
@Composable
fun EditPersonaProfilePicture(
    viewModel: EditPersonaViewModel,
    onNotifyError: (String) -> Unit,
) {
    val onProfilePicChanged: (String?) -> Unit = {
        if (viewModel.hasLoadedPersona)
            viewModel.personaProfilePic = it
    }

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri: Uri? ->
            coroutineScope.launch {
                if (uri != null) {
                    val newProfilePic = viewModel.importProfilePic(uri)
                    if(newProfilePic == null) {
                        onNotifyError(context.getString(R.string.error_could_not_open_image))
                        return@launch
                    }

                    onProfilePicChanged(newProfilePic)
                }
            }
        }
    )

    var openAlertDialog by remember { mutableStateOf(false) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        PersonaProfilePicture(
            profilePic = viewModel.personaProfilePic,
            inCache = viewModel.hasNewProfilePicDraft,
            useBorder = true,
            modifier = Modifier
                .size(120.dp)
        )

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            OutlinedButton(
                border = BorderStroke(1.dp, Color.Gray),
                onClick = {
                    picker.launch(PickVisualMediaRequest(
                            ActivityResultContracts.PickVisualMedia.ImageOnly
                        ))
                },
            ) {
                Text(
                    if (viewModel.personaProfilePic != null)
                        stringResource(R.string.replace_profile_picture)
                    else
                        stringResource(R.string.add_profile_picture)
                )
            }

            if (viewModel.personaProfilePic != null)
                OutlinedButton(
                    border = BorderStroke(1.dp, Color.Gray),
                    onClick = { openAlertDialog = true },
                ) { Text(stringResource(R.string.clear_current)) }
        }

        if (openAlertDialog) {
            DeleteConfirmationDialog(
                text = stringResource(R.string.delete_profile_picture_warning),
                onDismiss = { openAlertDialog = false },
                onConfirm = { onProfilePicChanged(null) }
            )
        }
    }
}
@Composable
fun EditPersonaColorPicker(
    viewModel: EditPersonaViewModel,
) {
    val spacing = 16.dp
    Column(
        verticalArrangement = Arrangement.spacedBy(spacing),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                border = BorderStroke(width = 1.dp, color = Color.Gray),
                shape = RoundedCornerShape(6.dp)
            )
            .padding(spacing)
    ) {
        val currentColorArgb = viewModel.personaColorTheme.toArgb()

        val listState = rememberLazyListState()
        LaunchedEffect(viewModel.hasLoadedPersona) {
            listState.animateScrollToItem(PersonaColorPalette.map { it.toArgb() }.indexOf(currentColorArgb))
        }

        LazyRow(
            state = listState,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            items(PersonaColorPalette) { color ->
                val isSelected = currentColorArgb == color.toArgb()
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(color.adaptToTheme())
                        .then(
                            if (isSelected) {
                                Modifier.border(
                                    width = 1.dp,
                                    color = Color.Gray,
                                    shape = CircleShape
                                )
                            } else {
                                Modifier
                            }
                        )
                        .clickable {
                            if (viewModel.hasLoadedPersona) {
                                viewModel.personaColorTheme = color
                            }
                        }
                )
            }
        }
    }
}
@Composable
fun EditPersonaTextFields(
    viewModel: EditPersonaViewModel,
) {
    OutlinedTextField(
        value = viewModel.personaName,
        onValueChange = {
            if (viewModel.hasLoadedPersona)
                viewModel.personaName = it

            viewModel.personaNameIsError = false
        },
        label = { Text(stringResource(R.string.persona_name_label)) },
        singleLine = true,
        isError = viewModel.personaNameIsError,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth()
    )


    OutlinedTextField(
        value = viewModel.personaBio,
        onValueChange = {
            if (viewModel.hasLoadedPersona)
                viewModel.personaBio = it
        },
        label = { Text(stringResource(R.string.persona_bio_label)) },
        maxLines = 6,
        minLines = 3,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
fun EditPersonaFinishButton(
    viewModel: EditPersonaViewModel,
    rootShowSnackbar: (String) -> Unit,
    rootNavController: NavController,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    Button(onClick = {
        coroutineScope.launch {
            if (viewModel.personaName.trim().isEmpty()) {
//                rootShowSnackbar(context.getString(R.string.error_persona_needs_name))
                viewModel.personaNameIsError = true
                return@launch
            }

            viewModel.commitProfilePic()

            if (viewModel.persona != null) {
                viewModel.updatePersona(viewModel.persona!!)
                rootShowSnackbar(context.getString(R.string.persona_updated_success))
            } else {
                viewModel.insertPersona()
                rootShowSnackbar(context.getString(R.string.persona_created_success))
            }

            rootNavController.popBackStack()
        }
    }) {
        Text(
            if (viewModel.persona != null)
                stringResource(R.string.edit_persona)
            else
                stringResource(R.string.create_persona)
        )
    }
}