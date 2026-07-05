package com.auth.thekami.ui.login

import android.app.Activity
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tech.thekami.kamiauth.auth.domain.AuthResult
import tech.thekami.kamiauth.auth.domain.usecase.SignInWithEmailUseCase
import tech.thekami.kamiauth.auth.domain.usecase.SignInWithGithubUseCase
import tech.thekami.kamiauth.auth.domain.usecase.SignInWithGoogleUseCase
import javax.inject.Inject

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val isSignedIn: Boolean = false
)

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val signInWithEmailUseCase: SignInWithEmailUseCase,
    private val signInWithGoogleUseCase: SignInWithGoogleUseCase,
    private val signInWithGithubUseCase: SignInWithGithubUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onEmailChanged(value: String) {
        _uiState.update { it.copy(email = value, errorMessage = null) }
    }

    fun onPasswordChanged(value: String) {
        _uiState.update { it.copy(password = value, errorMessage = null) }
    }

    fun signIn() {
        val currentState = _uiState.value
        if (currentState.isLoading) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            handleResult(signInWithEmailUseCase(currentState.email, currentState.password))
        }
    }

    fun signInWithGoogle(context: Context) {
        if (_uiState.value.isLoading) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            handleResult(signInWithGoogleUseCase(context))
        }
    }

    fun signInWithGithub(activity: Activity) {
        if (_uiState.value.isLoading) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            handleResult(signInWithGithubUseCase(activity))
        }
    }

    private fun handleResult(result: AuthResult<*>) {
        when (result) {
            is AuthResult.Success -> {
                _uiState.update { it.copy(isLoading = false, isSignedIn = true) }
            }
            is AuthResult.Failure -> {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = result.error.message)
                }
            }
        }
    }
}
