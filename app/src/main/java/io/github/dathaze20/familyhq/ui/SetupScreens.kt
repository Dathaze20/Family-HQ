package io.github.dathaze20.familyhq.ui

import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
fun FirebaseMissingScreen() {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Family HQ", style = MaterialTheme.typography.displaySmall, color = HQ.Violet)
        Spacer(Modifier.height(16.dp))
        Text(
            "This build has no Firebase project yet. Add the GOOGLE_SERVICES_JSON secret to the " +
                "GitHub repo and run the build again.",
            textAlign = TextAlign.Center,
            color = HQ.TextSecondary,
        )
    }
}

@Composable
fun LoadingScreen() {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator(color = HQ.Violet)
    }
}

@Composable
fun SignInScreen(vm: AppViewModel, haptics: Haptics, busy: Boolean) {
    val activity = LocalContext.current as Activity
    Column(
        Modifier.fillMaxSize().padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Family HQ", style = MaterialTheme.typography.displaySmall, color = HQ.TextPrimary)
        Spacer(Modifier.height(8.dp))
        Text(
            "Routines, real rewards and the whole house in one place.",
            color = HQ.TextSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(40.dp))
        GlowButton(
            text = if (busy) "Signing in…" else "Sign in with Google",
            brush = HQ.Sweep,
            haptics = haptics,
            enabled = !busy,
        ) { vm.signIn(activity) }
        Spacer(Modifier.height(16.dp))
        Text(
            "Parents sign in once on each phone. Kids pick their circle after that.",
            style = MaterialTheme.typography.bodySmall,
            color = HQ.TextSecondary,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun FamilySetupScreen(vm: AppViewModel, haptics: Haptics, busy: Boolean) {
    var joining by rememberSaveable { mutableStateOf(false) }
    var familyName by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    // One card at a time behind a two-way switch, so the whole screen fits without scrolling.
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
    ) {
        Text("Set up your family", style = MaterialTheme.typography.headlineMedium)
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(HQ.Surface)
                .padding(4.dp),
        ) {
            listOf("New family" to false, "Join a family" to true).forEach { (label, isJoin) ->
                val selected = joining == isJoin
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) (if (isJoin) HQ.sweep(HQ.Cyan) else HQ.Sweep) else Brush.linearGradient(listOf(HQ.Surface, HQ.Surface)))
                        .clickable { haptics.tick(); joining = isJoin }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, style = MaterialTheme.typography.labelLarge, color = if (selected) Color.White else HQ.TextSecondary)
                }
            }
        }

        if (!joining) {
            Panel(accent = HQ.Violet) {
                Text("Start with a ready-made morning routine. You can change every step later.", color = HQ.TextSecondary)
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = familyName,
                    onValueChange = { familyName = it.take(40) },
                    label = { Text("Family name") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(14.dp))
                GlowButton("Create family", HQ.Sweep, haptics, enabled = !busy) { vm.createFamily(familyName) }
            }
        } else {
            Panel(accent = HQ.Cyan) {
                Text("Enter the code shown in the Family section on the other parent's phone.", color = HQ.TextSecondary)
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.uppercase().take(6) },
                    label = { Text("6-character code") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(14.dp))
                GlowButton("Join", HQ.sweep(HQ.Cyan), haptics, enabled = !busy && code.length == 6) { vm.joinFamily(code) }
            }
        }
    }
}
