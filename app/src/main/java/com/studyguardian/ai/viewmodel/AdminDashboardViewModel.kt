package com.studyguardian.ai.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestoreException
import com.studyguardian.ai.domain.UiState
import com.studyguardian.ai.repository.StudentAccountRepository
import com.studyguardian.ai.repository.StudentCloudAccount
import com.studyguardian.ai.repository.friendlyFirestoreMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AdminDashboardUiState(
    val studentsState: UiState<List<StudentCloudAccount>> = UiState.Loading,
    val filteredStudents: List<StudentCloudAccount> = emptyList(),
    val searchQuery: String = "",
    val totalUsers: Int = 0,
    val activeUsers: Int = 0,
    val suspendedUsers: Int = 0,
    val actionMessage: String? = null,
    val isActionBusy: Boolean = false
)

class AdminDashboardViewModel(
    private val accountRepo: StudentAccountRepository,
    private val currentAdminUid: String
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    private val _actionMessage = MutableStateFlow<String?>(null)
    private val _actionBusy = MutableStateFlow(false)

    private val allStudentsFlow: StateFlow<UiState<List<StudentCloudAccount>>> =
        accountRepo.observeAllStudentsForAdmin()
            .map<List<StudentCloudAccount>, UiState<List<StudentCloudAccount>>> { list ->
                UiState.Success(list)
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                emit(UiState.Error(friendlyFirestoreMessage(fsErr ?: error)))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val uiState: StateFlow<AdminDashboardUiState> = combine(
        allStudentsFlow,
        _searchQuery,
        _actionMessage,
        _actionBusy
    ) { state, query, msg, busy ->
        val all = (state as? UiState.Success)?.data.orEmpty()
        val trimmed = query.trim()
        val filtered = if (trimmed.isBlank()) {
            all
        } else {
            all.filter {
                it.name.contains(trimmed, ignoreCase = true) ||
                    it.email.contains(trimmed, ignoreCase = true)
            }
        }
        AdminDashboardUiState(
            studentsState = state,
            filteredStudents = filtered,
            searchQuery = query,
            totalUsers = all.size,
            activeUsers = all.count { !it.isSuspended },
            suspendedUsers = all.count { it.isSuspended },
            actionMessage = msg,
            isActionBusy = busy
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AdminDashboardUiState())

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun toggleStudentStatus(student: StudentCloudAccount) {
        if (student.uid == currentAdminUid) {
            _actionMessage.value = "Owner admin account cannot suspend itself."
            return
        }
        val nextStatus = if (student.isSuspended) {
            StudentCloudAccount.STATUS_ACTIVE
        } else {
            StudentCloudAccount.STATUS_SUSPENDED
        }
        viewModelScope.launch {
            _actionBusy.value = true
            val res = accountRepo.setStudentAccountStatus(student.uid, nextStatus)
            _actionMessage.value = if (res.isSuccess) {
                "${student.name} is now $nextStatus."
            } else {
                res.exceptionOrNull()?.let { friendlyFirestoreMessage(it) } ?: "Status update failed."
            }
            _actionBusy.value = false
        }
    }

    fun deleteStudent(student: StudentCloudAccount) {
        if (student.uid == currentAdminUid) {
            _actionMessage.value = "Cannot delete the active owner admin record."
            return
        }
        viewModelScope.launch {
            _actionBusy.value = true
            val res = accountRepo.deleteStudentAccount(student.uid)
            _actionMessage.value = if (res.isSuccess) {
                "Deleted Firestore account record for ${student.name}."
            } else {
                res.exceptionOrNull()?.let { friendlyFirestoreMessage(it) } ?: "Delete failed."
            }
            _actionBusy.value = false
        }
    }
}
