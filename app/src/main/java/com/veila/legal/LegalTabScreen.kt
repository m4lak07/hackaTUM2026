package com.veila.legal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.veila.R
import com.veila.ui.AppScaffold
import com.veila.ui.BigChoiceButton

/**
 * The Law tab's own landing page: general country information on top, personal advice from a
 * real lawyer on the bottom - two different things (one is "legal information", the other can
 * become "legal advice" once a real lawyer answers), so two clearly separate entry points
 * rather than one combined screen.
 */
@Composable
fun LegalTabScreen(onGeneralInfo: () -> Unit, onPersonalAdvice: () -> Unit, onBack: () -> Unit, onQuickExit: () -> Unit) {
    AppScaffold(stringResource(R.string.legal_info), onQuickExit, onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            BigChoiceButton(
                title = stringResource(R.string.legal_tab_general_title),
                subtitle = stringResource(R.string.legal_tab_general_sub),
                onClick = onGeneralInfo,
                trailingIcon = R.drawable.ic_know_how,
            )
            BigChoiceButton(
                title = stringResource(R.string.legal_advice),
                subtitle = stringResource(R.string.legal_tab_advice_sub),
                onClick = onPersonalAdvice,
                trailingIcon = R.drawable.ic_nav_legal,
            )
        }
    }
}
