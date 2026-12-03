package online.lds.nos.ui.auth

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalAutofillManager
import net.lds.online.authui.AuthLoginScreen

@Composable
fun LoginScreen(
    viewModel: LoginViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsState()
    AuthLoginScreen(
        state = state,
        appTitle = "NOS",
        accountCaption = "Сессия как в веб-NOS: cookie PHPSESSID",
        onLoginChange = { viewModel.onEvent(LoginEvent.LoginChanged(it)) },
        onPasswordChange = { viewModel.onEvent(LoginEvent.PasswordChanged(it)) },
        onSubmit = { viewModel.onEvent(LoginEvent.Submit) },
        onDismissError = { viewModel.onEvent(LoginEvent.DismissError) },
        onRetry = { viewModel.loadData() },
        onRefresh = { viewModel.loadData(isRefreshing = true) },
        modifier = modifier,
    )
}

@Composable
fun LoginRoute(
    onAuthenticated: () -> Unit,
    authRepository: net.lds.online.network.nos.NosAuthRepository,
    appPreferences: online.lds.nos.data.AppPreferences,
    modifier: Modifier = Modifier,
) {
    val autofillManager = LocalAutofillManager.current
    val autofillRef = rememberUpdatedState(autofillManager)
    val onAuthRef = rememberUpdatedState(onAuthenticated)
    val viewModel = remember(authRepository, appPreferences) {
        LoginViewModel(
            onAuthenticated = {
                autofillRef.value?.commit()
                onAuthRef.value()
            },
            authRepository = authRepository,
            appPreferences = appPreferences,
        )
    }
    LoginScreen(viewModel = viewModel, modifier = modifier)
}
