package com.powerpos.mobile.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.powerpos.mobile.BuildConfig
import com.powerpos.mobile.ui.PosViewModel
import com.powerpos.mobile.ui.components.ShopLogoImage
import com.powerpos.mobile.ui.i18n.AppLanguage
import com.powerpos.mobile.ui.i18n.LocalAppStrings
import com.powerpos.mobile.ui.i18n.Text
import com.powerpos.mobile.ui.theme.Brand
import com.powerpos.mobile.ui.theme.BrandSoft

@Composable
fun LoginScreen(
    darkTheme: Boolean,
    viewModel: PosViewModel,
    onToggleTheme: () -> Unit,
    onToggleLanguage: () -> Unit,
    logoPath: String = "",
    shopName: String = "PowerPOS",
) {
    var username by rememberSaveable { mutableStateOf("admin") }
    var password by rememberSaveable { mutableStateOf("") }
    val background = Brush.verticalGradient(
        listOf(Color(0xFF0C1621), Color(0xFF132535), Color(0xFF1B3446)),
    )
    fun submit() = viewModel.login(username, password)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(background),
    ) {
        // On short landscape screens (Honor X7: 533 dp tall) the sign-in card
        // moves beside the brand so it fits without scrolling; portrait and
        // narrow screens keep the stacked, scrollable layout.
        val sideBySide = maxWidth >= 760.dp && maxWidth > maxHeight
        val horizontalPadding = if (sideBySide) 40.dp else 22.dp
        val verticalPadding = if (sideBySide) 12.dp else 40.dp

        Box(
            modifier = Modifier
                .size(300.dp)
                .offset(x = 230.dp, y = (-110).dp)
                .clip(CircleShape)
                .background(Brand.copy(alpha = 0.13f)),
        )
        Box(
            modifier = Modifier
                .size(240.dp)
                .align(Alignment.BottomStart)
                .offset(x = (-90).dp, y = 70.dp)
                .clip(CircleShape)
                .background(Color(0xFF2C6C83).copy(alpha = 0.16f)),
        )
        IconButton(
            onClick = onToggleTheme,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(10.dp),
        ) {
            Icon(
                if (darkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                contentDescription = if (darkTheme) "Switch to light theme" else "Switch to dark theme",
                tint = Color.White,
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = horizontalPadding, vertical = verticalPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (sideBySide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        LoginBrand(titleSize = 34.sp, logoPath = logoPath, shopName = shopName)
                        Spacer(Modifier.height(22.dp))
                        LoginFooter()
                    }
                    LoginCard(
                        username = username,
                        onUsernameChange = { username = it },
                        password = password,
                        onPasswordChange = { password = it },
                        onSubmit = { submit() },
                        onToggleLanguage = onToggleLanguage,
                        modifier = Modifier.width(430.dp),
                    )
                }
            } else {
                LoginBrand(titleSize = 32.sp, logoPath = logoPath, shopName = shopName)
                LoginCard(
                    username = username,
                    onUsernameChange = { username = it },
                    password = password,
                    onPasswordChange = { password = it },
                    onSubmit = { submit() },
                    onToggleLanguage = onToggleLanguage,
                    modifier = Modifier
                        .padding(top = 28.dp)
                        .widthIn(max = 440.dp)
                        .fillMaxWidth(),
                )
                Spacer(Modifier.height(20.dp))
                LoginFooter()
            }
        }
    }
}

@Composable
private fun LoginBrand(titleSize: androidx.compose.ui.unit.TextUnit, logoPath: String, shopName: String) {
    if (logoPath.isNotBlank()) {
        ShopLogoImage(
            path = logoPath,
            contentDescription = "$shopName logo",
            modifier = Modifier
                .widthIn(max = 310.dp)
                .fillMaxWidth(0.82f)
                .aspectRatio(10f / 3f),
            cornerRadius = 22.dp,
        )
    } else {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Brand,
            modifier = Modifier.size(66.dp),
            shadowElevation = 12.dp,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Outlined.Bolt,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(38.dp),
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            "PowerPOS",
            color = Color.White,
            fontSize = titleSize,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.6).sp,
        )
    }
    Spacer(Modifier.height(16.dp))
    Text(
        "Point of sale that keeps working when the internet doesn't.",
        color = Color(0xFFB9CBD9),
        fontSize = 13.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun LoginFooter() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF56D3B7)),
            )
            Spacer(Modifier.width(7.dp))
            Text(
                "SQLite · offline · no account needed on this device",
                color = Color(0xFFAFC2D1),
                style = MaterialTheme.typography.labelSmall,
            )
        }
        Text(
            "PowerPOS Kotlin ${BuildConfig.VERSION_NAME}",
            color = Color(0xFF7E97AA),
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
private fun LoginCard(
    username: String,
    onUsernameChange: (String) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onToggleLanguage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 20.dp,
        tonalElevation = 2.dp,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(horizontal = 22.dp, vertical = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Welcome back",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    onClick = onToggleLanguage,
                    shape = CircleShape,
                    color = BrandSoft,
                    contentColor = MaterialTheme.colorScheme.primary,
                ) {
                    Text(
                        if (strings.language == AppLanguage.EN) "TH" else "EN",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            Text(
                "Sign in to open the register on this device.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = username,
                onValueChange = onUsernameChange,
                label = { Text("Username") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Next),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = password,
                onValueChange = onPasswordChange,
                label = { Text("Password") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onSubmit,
                shape = RoundedCornerShape(15.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
            ) {
                Text("Sign in", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(14.dp))
            Text(
                "DEMO ACCOUNTS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    Triple("Admin", "admin", "admin123"),
                    Triple("Manager", "manager", "manager123"),
                    Triple("Cashier", "cashier", "cashier123"),
                ).forEach { (label, user, pass) ->
                    Surface(
                        onClick = {
                            onUsernameChange(user)
                            onPasswordChange(pass)
                        },
                        shape = CircleShape,
                        color = BrandSoft,
                        contentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    }
                }
            }
            Text(
                "New installs include the demo shop and accounts. Change the default passwords before real use.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}
