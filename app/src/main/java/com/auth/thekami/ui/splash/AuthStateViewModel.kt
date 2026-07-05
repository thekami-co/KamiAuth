package com.auth.thekami.ui.splash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import tech.thekami.kamiauth.auth.domain.usecase.ObserveAuthStateUseCase
import javax.inject.Inject

sealed interface AuthStartState {
    data object Loading : AuthStartState
    data object SignedIn : AuthStartState
    data object SignedOut : AuthStartState
}

@HiltViewModel
class AuthStateViewModel @Inject constructor(
    observeAuthStateUseCase: ObserveAuthStateUseCase
) : ViewModel() {

    val startState: StateFlow<AuthStartState> = observeAuthStateUseCase()
        .map { user ->
            if (user != null) AuthStartState.SignedIn else AuthStartState.SignedOut
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AuthStartState.Loading
        )
}
