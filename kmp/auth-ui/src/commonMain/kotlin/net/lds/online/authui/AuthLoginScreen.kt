@file:OptIn(ExperimentalCupertinoApi::class)

package net.lds.online.authui

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexzhirkevich.cupertino.CupertinoActivityIndicator
import io.github.alexzhirkevich.cupertino.CupertinoAlertDialog
import io.github.alexzhirkevich.cupertino.CupertinoButton
import io.github.alexzhirkevich.cupertino.CupertinoScaffold
import io.github.alexzhirkevich.cupertino.CupertinoSurface
import io.github.alexzhirkevich.cupertino.CupertinoText
import io.github.alexzhirkevich.cupertino.CupertinoTopAppBar
import io.github.alexzhirkevich.cupertino.ExperimentalCupertinoApi
import io.github.alexzhirkevich.cupertino.default
import io.github.alexzhirkevich.cupertino.section.CupertinoSection
import io.github.alexzhirkevich.cupertino.section.CupertinoSectionDefaults
import io.github.alexzhirkevich.cupertino.section.SectionItem
import io.github.alexzhirkevich.cupertino.section.sectionTitle
import io.github.alexzhirkevich.cupertino.theme.CupertinoTheme
import net.lds.online.ui.base.BaseScreenLayout
import net.lds.online.ui.base.ScreenState
import net.lds.online.ui.dashboard.authContentMaxWidth
import net.lds.online.ui.dashboard.rememberAuthFormLayoutMetrics
import net.lds.online.ui.dashboard.rememberWindowWidth

/**
 * Shared Cupertino login form. Product apps supply [appTitle], [accountCaption]
 * and wire their own ViewModel / auth repository outside this module.
 */
@Composable
fun AuthLoginScreen(
    state: ScreenState<AuthLoginFormData>,
    appTitle: String,
    accountCaption: String,
    onLoginChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismissError: () -> Unit,
    onRetry: () -> Unit = {},
    onRefresh: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val windowWidth = rememberWindowWidth()
    val metrics = rememberAuthFormLayoutMetrics(windowWidth.authContentMaxWidth)
    val submit = rememberUpdatedState(onSubmit)

    val desktopSafeInsets = ScaffoldDefaults.contentWindowInsets
    CupertinoScaffold(
        contentWindowInsets = desktopSafeInsets,
        topBar = {
            CupertinoTopAppBar(
                windowInsets = TopAppBarDefaults.windowInsets,
                title = {
                    CupertinoText(
                        text = appTitle,
                        style = CupertinoTheme.typography.largeTitle.copy(fontSize = metrics.titleSp.sp),
                    )
                },
            )
        },
    ) { scaffoldPadding ->
        BaseScreenLayout(
            state = state,
            onRefresh = onRefresh,
            onRetry = onRetry,
            modifier = modifier.padding(scaffoldPadding),
        ) { data ->
            CupertinoSurface(
                modifier = Modifier.fillMaxSize(),
                color = CupertinoTheme.colorScheme.systemGroupedBackground,
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize().imePadding()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = maxHeight)
                            .verticalScroll(rememberScrollState())
                            .padding(
                                horizontal = metrics.horizontalPadding,
                                vertical = metrics.verticalPadding,
                            ),
                        verticalArrangement = if (metrics.centerVertically) {
                            Arrangement.Center
                        } else {
                            Arrangement.Top
                        },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = metrics.innerWidth)
                                .fillMaxWidth(),
                        ) {
                            CupertinoText(
                                text = "Вход в систему",
                                style = CupertinoTheme.typography.title2.copy(
                                    fontSize = (metrics.titleSp - 2).coerceAtLeast(18).sp,
                                ),
                                modifier = Modifier.padding(bottom = metrics.contentGap),
                            )

                            CupertinoSection(
                                title = { CupertinoText("Учётная запись".sectionTitle()) },
                                caption = { CupertinoText(accountCaption) },
                            ) {
                                SectionItem {
                                    val loginInteraction = remember { MutableInteractionSource() }
                                    val loginFocused by loginInteraction.collectIsFocusedAsState()
                                    val onLogin by rememberUpdatedState(onLoginChange)
                                    CupertinoLoginField(
                                        value = data.login,
                                        onValueChange = { onLogin(it) },
                                        interactionSource = loginInteraction,
                                        trailingIcon = {
                                            CupertinoSectionDefaults.TextFieldClearButton(
                                                visible = loginFocused && data.login.isNotEmpty(),
                                                onClick = { onLogin("") },
                                            )
                                        },
                                    )
                                }
                                SectionItem {
                                    CupertinoPasswordField(
                                        value = data.password,
                                        onValueChange = onPasswordChange,
                                        keyboardActions = KeyboardActions(onDone = { submit.value() }),
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(CupertinoSectionDefaults.PaddingValues),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CupertinoButton(
                                    onClick = { submit.value() },
                                    enabled = !data.isSubmitting,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    if (data.isSubmitting) {
                                        CupertinoActivityIndicator()
                                    } else {
                                        CupertinoText("Вход")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            data.errorMessage?.let { message ->
                CupertinoAlertDialog(
                    onDismissRequest = onDismissError,
                    title = { CupertinoText("Ошибка входа") },
                    message = { CupertinoText(message) },
                ) {
                    default(onClick = onDismissError) {
                        CupertinoText("Понятно")
                    }
                }
            }
        }
    }
}
