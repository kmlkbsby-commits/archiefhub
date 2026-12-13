package com.example.domain.compliance

import com.example.data.auth.GoogleAuthUiClient
import com.example.data.local.PreferencesManager
import com.example.data.repository.AiAssistantRepository
import com.example.data.repository.ArchiefRepository
import com.example.data.repository.FirestoreRepository
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DeleteUserAccountUseCase @Inject constructor(
    private val repository: ArchiefRepository,
    private val assistantRepository: AiAssistantRepository,
    private val firestoreRepository: FirestoreRepository,
    private val preferencesManager: PreferencesManager,
    private val googleAuthUiClient: GoogleAuthUiClient
) {
    suspend fun execute(
        reauthRequiredMessage: String,
        genericErrorMessage: String
    ): AccountDeletionUiState {
        return try {
            val currentUser = firestoreRepository.currentUser()
            val uid = currentUser?.uid

            if (currentUser != null) {
                when (val cloudOutcome = firestoreRepository.deleteAccountCompletely()) {
                    is FirestoreRepository.CloudDeletionOutcome.Deleted -> Unit
                    is FirestoreRepository.CloudDeletionOutcome.RequiresReauth -> {
                        return AccountDeletionUiState.RequiresReauth(reauthRequiredMessage)
                    }
                    is FirestoreRepository.CloudDeletionOutcome.Failed -> {
                        return AccountDeletionUiState.Error(
                            cloudOutcome.cause.localizedMessage ?: genericErrorMessage
                        )
                    }
                }
            }

            googleAuthUiClient.signOut()
            preferencesManager.clearAllData()
            repository.clearAllLocalUserAndCachedData(uid)
            assistantRepository.clearHistory()

            AccountDeletionUiState.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AccountDeletionUiState.Error(e.localizedMessage ?: genericErrorMessage)
        }
    }
}
