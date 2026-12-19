package dev.lucasangelo.thoughtcabinet.viewmodel

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.lucasangelo.thoughtcabinet.data.AppRepository
import dev.lucasangelo.thoughtcabinet.data.PersonaEntity
import dev.lucasangelo.thoughtcabinet.util.cleanupDrafts
import dev.lucasangelo.thoughtcabinet.util.copyInInternalStorage
import dev.lucasangelo.thoughtcabinet.util.copyUriToInternalStorage
import dev.lucasangelo.thoughtcabinet.util.draftsDir
import dev.lucasangelo.thoughtcabinet.util.getFileExtension
import dev.lucasangelo.thoughtcabinet.util.profilePicDir
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class EditPersonaViewModel(
    private val repository: AppRepository,
    application: Application,
) : AndroidViewModel(application) {
    // NOTE: using Two-Way Data Binding here for simplicity’s sake
    // might change in the future, I just don't wanna write a bunch of setters for such a simple screen rn
    var personaName by mutableStateOf("")
    var personaBio by mutableStateOf("")
    var personaProfilePic by mutableStateOf<String?>(null)
    var personaColorTheme by mutableStateOf(Color.Black)

    var personaNameIsError by mutableStateOf(false)

    var hasLoadedPersona by mutableStateOf(false)
        private set
    var persona by mutableStateOf<PersonaEntity?>(null)
        private set
    fun fetchPersona(id: Long?) {
        if (hasLoadedPersona) return
        viewModelScope.launch {
            persona = if (id != null) repository.getPersona(id) else null
            persona?.let {
                personaName = it.name
                personaBio = it.bio
                personaProfilePic = it.profilePic
                personaColorTheme = Color(it.colorTheme)
            }
            hasLoadedPersona = true
        }
    }

    var hasNewProfilePicDraft by mutableStateOf(false)
        private set
    suspend fun importProfilePic(uri: Uri) : String? = withContext(Dispatchers.IO)  {
        val context = getApplication<Application>()

        val newProfilePic = "${UUID.randomUUID()}.${getFileExtension(context, uri)}"
        val copyResult = copyUriToInternalStorage(
            context = context,
            uri = uri,
            fileParentDir = context.cacheDir,
            fileName = draftsDir + newProfilePic
        )
        if (copyResult != null) {
            hasNewProfilePicDraft = true
            return@withContext newProfilePic
        } else {
            return@withContext null
        }
    }
    suspend fun commitProfilePic() = withContext(Dispatchers.IO) {
        if (personaProfilePic.isNullOrEmpty() || !hasNewProfilePicDraft)
            return@withContext

        val context = getApplication<Application>()
        copyInInternalStorage(
            context.cacheDir, draftsDir + personaProfilePic,
            context.filesDir, profilePicDir + personaProfilePic
        )
    }
    fun cleanupProfilePicDrafts() = viewModelScope.launch {
        cleanupDrafts(getApplication<Application>())
    }

    fun updatePersona(from: PersonaEntity) = viewModelScope.launch {
        repository.updatePersona(
            from,
            personaName,
            personaBio,
            personaProfilePic,
            personaColorTheme
        )
    }
    fun insertPersona() = viewModelScope.launch {
        repository.insertPersona(
            personaName,
            personaBio,
            personaProfilePic,
            personaColorTheme
        )
    }
}