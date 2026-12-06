package com.waqar.institute.enterprise

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.PortalRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Collections
import java.util.WeakHashMap

data class EnterprisePortalUiState(
    val isLoading: Boolean = false,
    val uid: String = "",
    val role: PortalRole = PortalRole.STUDENT,
    val documents: List<StudentDocumentRecord> = emptyList(),
    val academicRecords: List<StudentAcademicRecord> = emptyList(),
    val serviceRecords: List<StudentServiceRecord> = emptyList(),
    val infoRecords: List<StudentInfoRecord> = emptyList(),
    val calendarEvents: List<AcademicCalendarEvent> = emptyList(),
    val statusMessage: String? = null
)

/**
 * Read-only state holder for the Student enterprise hubs.
 *
 * Bound strictly to the authenticated uid + [PortalRole]; exposes NO write methods.
 * [clearAll] (companion) wipes every live instance and is called from
 * `InstituteViewModel.signOut()` so shared-device accounts never leak cached data.
 */
class EnterprisePortalViewModel : ViewModel() {

    private val repository = EnterprisePortalRepository()

    private val _uiState = MutableStateFlow(EnterprisePortalUiState())
    val uiState: StateFlow<EnterprisePortalUiState> = _uiState.asStateFlow()

    private var loaderJob: Job? = null

    init {
        registerInstance(this)
    }

    fun bind(uid: String, role: PortalRole) {
        if (uid.isBlank()) {
            clearAll()
            return
        }
        val changed = _uiState.value.uid != uid || _uiState.value.role != role
        if (!changed && _uiState.value.isLoading) return
        _uiState.update { it.copy(uid = uid, role = role) }
        loadAll()
    }

    fun loadAll() {
        val uid = _uiState.value.uid
        if (uid.isBlank()) return
        loaderJob?.cancel()
        loaderJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, statusMessage = null) }
            withContext(Dispatchers.IO) {
                val documents = repository.loadOwnedDocuments(uid)
                val academic = repository.loadOwnedAcademicRecords(uid)
                val services = repository.loadOwnedServiceRecords(uid)
                val info = repository.loadOwnedInfoRecords(uid)
                val calendar = repository.loadAcademicCalendar()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        documents = documents,
                        academicRecords = academic,
                        serviceRecords = services,
                        infoRecords = info,
                        calendarEvents = calendar
                    )
                }
            }
        }
    }

    /** Instance reset: drops every cached record for this hub. */
    fun clearAll() {
        loaderJob?.cancel()
        loaderJob = null
        _uiState.value = EnterprisePortalUiState()
    }

    override fun onCleared() {
        clearAll()
        unregisterInstance(this)
        super.onCleared()
    }

    companion object {
        private val activeInstances: MutableSet<EnterprisePortalViewModel> =
            Collections.synchronizedSet(Collections.newSetFromMap(WeakHashMap()))

        internal fun registerInstance(vm: EnterprisePortalViewModel) {
            activeInstances.add(vm)
        }

        internal fun unregisterInstance(vm: EnterprisePortalViewModel) {
            activeInstances.remove(vm)
        }

        /**
         * Clears cached Student data for every live hub instance.
         * Wired into `InstituteViewModel.signOut()`.
         */
        fun clearAll() {
            val snapshot = synchronized(activeInstances) { activeInstances.toList() }
            snapshot.forEach { it.clearAll() }
        }
    }
}
