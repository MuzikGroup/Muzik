/**
 * Muzik Project (C) 2026
 * Licensed under GPL-3.0 | Built by Ignatius (lead developer) and the Pipo Team
 */

package com.muzikgroup.music.ui.screens

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import com.muzikgroup.innertube.YouTube
import com.muzikgroup.innertube.utils.parseCookieString
import com.muzikgroup.music.LocalPlayerAwareWindowInsets
import com.muzikgroup.music.R
import com.muzikgroup.music.constants.AccountChannelHandleKey
import com.muzikgroup.music.constants.AccountEmailKey
import com.muzikgroup.music.constants.AccountNameKey
import com.muzikgroup.music.constants.DataSyncIdKey
import com.muzikgroup.music.constants.DarkModeKey
import com.muzikgroup.music.constants.InnerTubeCookieKey
import com.muzikgroup.music.constants.LoginRememberCredentialsKey
import com.muzikgroup.music.constants.PureBlackKey
import com.muzikgroup.music.constants.VisitorDataKey
import com.muzikgroup.music.ui.component.IconButton
import com.muzikgroup.music.ui.component.InfoLabel
import com.muzikgroup.music.ui.component.TextFieldDialog
import com.muzikgroup.music.ui.screens.settings.DarkMode
import com.muzikgroup.music.ui.utils.backToMain
import com.muzikgroup.music.utils.rememberEnumPreference
import com.muzikgroup.music.utils.rememberPreference
import com.muzikgroup.music.utils.reportException
import com.muzikgroup.music.utils.safeDataStoreEdit
import com.muzikgroup.music.viewmodels.AccountSettingsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * Neomorphic palette for the sign-in experience. Every color is derived from
 * the app's live Material color scheme, so the screen always matches the rest
 * of the app: the user's accent-color preference, dark mode and pure-black
 * settings all flow through automatically instead of being hardcoded.
 */
private data class LoginPalette(
    val bgTop: Color,
    val bgBottom: Color,
    val glowA: Color,
    val glowB: Color,
    val glowC: Color,
    val cardTop: Color,
    val cardBottom: Color,
    val cardBorder: Color,
    val cardShadow: Color,
    val heading: Color,
    val subText: Color,
    val hintText: Color,
    val accentTop: Color,
    val accentBottom: Color,
    val onAccent: Color,
    val accentGlow: Color,
    val error: Color,
) {
    companion object {
        /**
         * Builds the palette from the app's [ColorScheme]. [dark] and
         * [pureBlack] mirror the app's theme preferences, so pure-black users
         * get a truly black backdrop here too.
         */
        fun from(
            colorScheme: ColorScheme,
            dark: Boolean,
            pureBlack: Boolean,
        ): LoginPalette {
            val primary = colorScheme.primary
            val accentTop = primary
            val accentBottom = lerp(primary, Color.Black, if (dark) 0.30f else 0.22f)
            val onAccent = colorScheme.onPrimary

            return if (dark) {
                LoginPalette(
                    bgTop = if (pureBlack) Color.Black else colorScheme.surfaceContainerLowest,
                    bgBottom = if (pureBlack) Color.Black else colorScheme.surfaceContainerLow,
                    glowA = primary.copy(alpha = 0.30f),
                    glowB = colorScheme.secondary.copy(alpha = 0.26f),
                    glowC = colorScheme.tertiary.copy(alpha = 0.30f),
                    cardTop = colorScheme.surfaceContainerHigh,
                    cardBottom = colorScheme.surfaceContainer,
                    cardBorder = colorScheme.outlineVariant,
                    cardShadow = Color.Black.copy(alpha = 0.70f),
                    heading = colorScheme.onSurface,
                    subText = colorScheme.onSurfaceVariant,
                    hintText = colorScheme.onSurfaceVariant.copy(alpha = 0.80f),
                    accentTop = accentTop,
                    accentBottom = accentBottom,
                    onAccent = onAccent,
                    accentGlow = primary.copy(alpha = 0.45f),
                    error = colorScheme.error,
                )
            } else {
                LoginPalette(
                    bgTop = colorScheme.surfaceContainerLowest,
                    bgBottom = lerp(colorScheme.surfaceContainerLowest, primary, 0.14f),
                    glowA = primary.copy(alpha = 0.22f),
                    glowB = colorScheme.secondary.copy(alpha = 0.20f),
                    glowC = colorScheme.tertiary.copy(alpha = 0.16f),
                    cardTop = lerp(Color.White, colorScheme.surfaceContainerLowest, 0.30f),
                    cardBottom = lerp(colorScheme.surfaceContainerLowest, primary, 0.07f),
                    cardBorder = Color.White,
                    cardShadow = colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                    heading = colorScheme.onSurface,
                    subText = colorScheme.onSurfaceVariant,
                    hintText = colorScheme.outline,
                    accentTop = accentTop,
                    accentBottom = accentBottom,
                    onAccent = onAccent,
                    accentGlow = primary.copy(alpha = 0.32f),
                    error = colorScheme.error,
                )
            }
        }
    }
}

/**
 * Soft radial "glow" circle used as background decoration. Radial gradients
 * fade to transparent, so this renders consistently on every API level
 * (no Modifier.blur needed).
 */
@Composable
private fun GlowCircle(
    diameter: Dp,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .size(diameter)
                .background(
                    Brush.radialGradient(listOf(color, Color.Transparent)),
                    CircleShape,
                ),
    )
}

/**
 * Raised neomorphic surface: subtle elevation shadow, soft vertical surface
 * gradient and a bright 1dp edge highlight that produces the embossed look
 * from the reference design.
 */
@Composable
private fun NeoCard(
    modifier: Modifier = Modifier,
    shape: Shape,
    palette: LoginPalette,
    elevation: Dp = 10.dp,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier =
            modifier
                .shadow(
                    elevation = elevation,
                    shape = shape,
                    clip = false,
                    ambientColor = palette.cardShadow,
                    spotColor = palette.cardShadow,
                )
                .clip(shape)
                .background(Brush.verticalGradient(listOf(palette.cardTop, palette.cardBottom)))
                .border(1.dp, palette.cardBorder, shape)
                .padding(contentPadding),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

/**
 * Glossy blue gradient pill button with an inner top-gloss highlight and a
 * translucent circular arrow badge — the primary call-to-action.
 */
@Composable
private fun GlossyAccentButton(
    text: String,
    palette: LoginPalette,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(percent = 50)
    Box(
        modifier =
            modifier
                .height(58.dp)
                .shadow(
                    elevation = 18.dp,
                    shape = shape,
                    clip = false,
                    ambientColor = palette.accentGlow,
                    spotColor = palette.accentGlow,
                )
                .clip(shape)
                .background(Brush.verticalGradient(listOf(palette.accentTop, palette.accentBottom)))
                .border(1.dp, Color.White.copy(alpha = 0.25f), shape)
                .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        // Top gloss highlight
        Box(
            Modifier
                .fillMaxWidth()
                .height(28.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.30f), Color.Transparent)
                    )
                ),
        )
        Text(
            text = text,
            color = palette.onAccent,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.Center),
        )
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 10.dp)
                .size(38.dp)
                .background(palette.onAccent.copy(alpha = 0.22f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.arrow_forward),
                contentDescription = null,
                tint = palette.onAccent,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * Neomorphic single-line input pill mirroring the reference design's
 * Username / Password fields: leading icon, placeholder, optional secret
 * masking and an optional trailing toggle. Fully functional — it feeds the
 * token login.
 */
@Composable
private fun NeoInputField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    hint: String,
    leadingIcon: Int,
    palette: LoginPalette,
    modifier: Modifier = Modifier,
    masked: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    onImeAction: (() -> Unit)? = null,
) {
    NeoCard(
        modifier = modifier.height(58.dp),
        shape = RoundedCornerShape(percent = 50),
        palette = palette,
        elevation = 10.dp,
        contentPadding = PaddingValues(horizontal = 18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painterResource(leadingIcon),
                contentDescription = null,
                tint = palette.hintText,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(12.dp))
            Box(Modifier.weight(1f)) {
                if (value.text.isEmpty()) {
                    Text(
                        text = hint,
                        color = palette.hintText.copy(alpha = 0.75f),
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle =
                        TextStyle(
                            color = palette.heading,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                    visualTransformation =
                        if (masked) {
                            PasswordVisualTransformation()
                        } else {
                            VisualTransformation.None
                        },
                    keyboardOptions =
                        KeyboardOptions(
                            keyboardType = if (masked) KeyboardType.Password else KeyboardType.Ascii,
                            imeAction = ImeAction.Done,
                        ),
                    keyboardActions = KeyboardActions(onDone = { onImeAction?.invoke() }),
                    cursorBrush = SolidColor(palette.accentTop),
                )
            }
            trailing?.invoke()
        }
    }
}

/**
 * Square neomorphic quick-action tile (the reference design's social row):
 * used for Google sign-in and the advanced token template editor.
 */
@Composable
private fun SocialSquircle(
    palette: LoginPalette,
    contentDescriptionText: String,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .size(68.dp)
                .semantics { contentDescription = contentDescriptionText }
                .shadow(
                    elevation = 12.dp,
                    shape = RoundedCornerShape(22.dp),
                    clip = false,
                    ambientColor = palette.cardShadow,
                    spotColor = palette.cardShadow,
                )
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.verticalGradient(listOf(palette.cardTop, palette.cardBottom)))
                .border(1.dp, palette.cardBorder, RoundedCornerShape(22.dp))
                .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        icon()
    }
}

/**
 * The redesigned sign-in landing screen, matched to the premium neomorphic
 * login-form reference: logo squircle, welcome headline, a functional token
 * form (cookie + optional visitor data), remember-me, help link, glossy
 * login button and real quick actions. Nothing here is decorative-but-dead:
 * every interactive element performs a real action.
 */
@Composable
private fun LoginWelcomeContent(
    palette: LoginPalette,
    isDarkTheme: Boolean,
    rememberCredentials: Boolean,
    onRememberChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    onBackLong: () -> Unit,
    onToggleTheme: () -> Unit,
    onGoogleSignIn: () -> Unit,
    onTokenSignIn: () -> Unit,
    onSubmitToken: (cookie: String, visitorData: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    // Pre-fill from the stored credentials when "Remember me" is enabled —
    // the same behavior the old advanced dialog had.
    val (storedCookie, _) = rememberPreference(InnerTubeCookieKey, "")
    val (storedVisitorData, _) = rememberPreference(VisitorDataKey, "")

    var cookieValue by remember { mutableStateOf(TextFieldValue(if (rememberCredentials) storedCookie else "")) }
    var visitorValue by remember { mutableStateOf(TextFieldValue(if (rememberCredentials) storedVisitorData else "")) }
    var cookieMasked by remember { mutableStateOf(true) }
    var formError by remember { mutableStateOf<String?>(null) }
    var showTokenHelp by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }

    fun submitTokenLogin() {
        if (submitting) return

        val raw = cookieValue.text.trim()
        val cookie =
            when {
                raw.startsWith("***INNERTUBE COOKIE***") ->
                    // Tolerate a pasted (single-line) template as well as a raw cookie.
                    raw.substringAfter("***INNERTUBE COOKIE*** =").substringBefore("***").trim()
                else -> raw
            }

        val valid =
            cookie.isNotEmpty() &&
                runCatching { "SAPISID" in parseCookieString(cookie) }.getOrDefault(false)

        if (!valid) {
            formError = context.getString(R.string.login_error_invalid_token)
            return
        }

        formError = null
        submitting = true
        onSubmitToken(cookie, visitorValue.text.trim())
        // The app restarts on success. If DataStore failed and no restart
        // happens, re-enable the button after a short grace period.
        coroutineScope.launch {
            delay(5000)
            submitting = false
        }
    }
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(palette.bgTop, palette.bgBottom))),
    ) {
        // Decorative soft glows + a thin ring, echoing the reference layout.
        GlowCircle(420.dp, palette.glowA, Modifier.align(Alignment.TopStart).offset((-170).dp, (-150).dp))
        GlowCircle(150.dp, palette.glowB, Modifier.align(Alignment.TopEnd).offset(40.dp, 120.dp))
        GlowCircle(300.dp, palette.glowC, Modifier.align(Alignment.CenterEnd).offset(150.dp, (-40).dp))
        GlowCircle(320.dp, palette.glowA, Modifier.align(Alignment.BottomStart).offset((-140).dp, (-40).dp))
        GlowCircle(380.dp, palette.glowC, Modifier.align(Alignment.BottomEnd).offset(120.dp, 200.dp))
        Box(
            Modifier
                .align(Alignment.TopStart)
                .offset((-120).dp, (-80).dp)
                .size(360.dp)
                .border(1.5.dp, palette.glowA, CircleShape),
        )

        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(LocalPlayerAwareWindowInsets.current)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = onBack,
                    onLongClick = onBackLong,
                ) {
                    NeoCard(
                        modifier = Modifier.size(46.dp),
                        shape = CircleShape,
                        palette = palette,
                        elevation = 8.dp,
                    ) {
                        Icon(
                            painterResource(R.drawable.arrow_back),
                            contentDescription = null,
                            tint = palette.heading,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                IconButton(
                    onClick = onToggleTheme,
                    onLongClick = onToggleTheme,
                ) {
                    NeoCard(
                        modifier = Modifier.size(46.dp),
                        shape = RoundedCornerShape(16.dp),
                        palette = palette,
                        elevation = 8.dp,
                    ) {
                        Icon(
                            painterResource(if (isDarkTheme) R.drawable.light_mode else R.drawable.dark_mode),
                            contentDescription = null,
                            tint = palette.heading,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(28.dp))

            // App logo on a raised squircle, backed by a soft theme-colored
            // halo so the brand mark sits right on top of the app palette.
            Box(contentAlignment = Alignment.Center) {
                GlowCircle(210.dp, palette.accentGlow)
                NeoCard(
                    modifier = Modifier.size(132.dp),
                    shape = RoundedCornerShape(38.dp),
                    palette = palette,
                    elevation = 16.dp,
                ) {
                    Image(
                        painter = painterResource(R.drawable.muzik_m),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(72.dp),
                    )
                }
            }

            Spacer(Modifier.height(28.dp))

            Text(
                text = stringResource(R.string.login_welcome_title),
                color = palette.heading,
                fontSize = 34.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(6.dp))

            Text(
                text = stringResource(R.string.login_welcome_subtitle),
                color = palette.subText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 3.sp,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(40.dp))

            // Info pill
            NeoCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                palette = palette,
                elevation = 8.dp,
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painterResource(R.drawable.person),
                        contentDescription = null,
                        tint = palette.hintText,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.login_youtube_info),
                        color = palette.hintText,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            // Credential fields — the reference design's Username/Password
            // slots, mapped to Muzik's real token login. The cookie is the
            // secret (masked, with a reveal toggle); visitor data is optional.
            NeoInputField(
                value = cookieValue,
                onValueChange = {
                    cookieValue = it
                    formError = null
                },
                hint = stringResource(R.string.login_token_hint),
                leadingIcon = R.drawable.key,
                palette = palette,
                modifier = Modifier.fillMaxWidth(),
                masked = cookieMasked,
                trailing = {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxHeight()
                                .width(40.dp)
                                .clip(RoundedCornerShape(percent = 50))
                                .clickable { cookieMasked = !cookieMasked },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painterResource(if (cookieMasked) R.drawable.lock else R.drawable.lock_open),
                            contentDescription = null,
                            tint = palette.hintText,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
                onImeAction = ::submitTokenLogin,
            )

            Spacer(Modifier.height(14.dp))

            NeoInputField(
                value = visitorValue,
                onValueChange = {
                    visitorValue = it
                    formError = null
                },
                hint = stringResource(R.string.login_visitor_hint),
                leadingIcon = R.drawable.token,
                palette = palette,
                modifier = Modifier.fillMaxWidth(),
                onImeAction = ::submitTokenLogin,
            )

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onRememberChange(!rememberCredentials) }
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val checkShape = RoundedCornerShape(8.dp)
                    Box(
                        modifier =
                            Modifier
                                .size(24.dp)
                                .shadow(
                                    elevation = 4.dp,
                                    shape = checkShape,
                                    clip = false,
                                    ambientColor = palette.cardShadow,
                                    spotColor = palette.cardShadow,
                                )
                                .clip(checkShape)
                                .background(
                                    if (rememberCredentials) {
                                        Brush.verticalGradient(listOf(palette.accentTop, palette.accentBottom))
                                    } else {
                                        Brush.verticalGradient(listOf(palette.cardTop, palette.cardBottom))
                                    },
                                )
                                .border(
                                    1.dp,
                                    if (rememberCredentials) Color.White.copy(alpha = 0.3f) else palette.cardBorder,
                                    checkShape,
                                ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (rememberCredentials) {
                            Icon(
                                painterResource(R.drawable.check),
                                contentDescription = null,
                                tint = palette.onAccent,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.login_remember_me),
                        color = palette.heading,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }

                Text(
                    text = stringResource(R.string.login_token_help_link),
                    color = palette.accentTop,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = { showTokenHelp = true })
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                )
            }

            Spacer(Modifier.height(20.dp))

            GlossyAccentButton(
                text = stringResource(R.string.login),
                palette = palette,
                modifier = Modifier.fillMaxWidth(),
                onClick = ::submitTokenLogin,
            )

            formError?.let { message ->
                Spacer(Modifier.height(12.dp))
                Text(
                    text = message,
                    color = palette.error,
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(26.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .weight(1f)
                        .height(1.dp)
                        .background(palette.subText.copy(alpha = 0.35f)),
                )
                Text(
                    text = stringResource(R.string.login_or_continue_with),
                    color = palette.subText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 2.sp,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
                Box(
                    Modifier
                        .weight(1f)
                        .height(1.dp)
                        .background(palette.subText.copy(alpha = 0.35f)),
                )
            }

            Spacer(Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SocialSquircle(
                    palette = palette,
                    contentDescriptionText = stringResource(R.string.login_google_cta),
                    onClick = onGoogleSignIn,
                ) {
                    Image(
                        painter = painterResource(R.drawable.google_g),
                        contentDescription = null,
                        modifier = Modifier.size(28.dp),
                    )
                }

                Spacer(Modifier.width(18.dp))

                SocialSquircle(
                    palette = palette,
                    contentDescriptionText = stringResource(R.string.advanced_login),
                    onClick = onTokenSignIn,
                ) {
                    Icon(
                        painterResource(R.drawable.token),
                        contentDescription = null,
                        tint = palette.heading,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }

            Spacer(Modifier.height(36.dp))

            Text(
                text = stringResource(R.string.login_footer_tagline),
                color = palette.subText.copy(alpha = 0.85f),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 2.5.sp,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(24.dp))
        }
    }

    if (showTokenHelp) {
        AlertDialog(
            onDismissRequest = { showTokenHelp = false },
            title = { Text(stringResource(R.string.login_help_title)) },
            text = { Text(stringResource(R.string.login_help_body), fontSize = 14.sp) },
            confirmButton = {
                TextButton(onClick = { showTokenHelp = false }) {
                    Text(stringResource(R.string.dismiss))
                }
            },
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(navController: NavController) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var isCompletingLogin by remember { mutableStateOf(false) }

    var webView by remember { mutableStateOf<WebView?>(null) }
    var visitorDataFromWeb by remember { mutableStateOf("") }
    var dataSyncIdFromWeb by remember { mutableStateOf("") }

    var showWebView by remember { mutableStateOf(false) }
    var loadProgress by remember { mutableStateOf(0) }
    var showTokenEditor by remember { mutableStateOf(false) }

    // Respect the app's in-app dark mode preference (not just the system one).
    val isSystemDark = isSystemInDarkTheme()
    val (darkTheme, setDarkTheme) = rememberEnumPreference(DarkModeKey, defaultValue = DarkMode.AUTO)
    val useDarkTheme =
        remember(darkTheme, isSystemDark) {
            if (darkTheme == DarkMode.AUTO) isSystemDark else darkTheme == DarkMode.ON
        }
    // Palette follows the app theme: the user's accent color, dark mode and
    // pure-black preferences all come from the same Material scheme the rest
    // of the UI uses.
    val colorScheme = MaterialTheme.colorScheme
    val (pureBlackEnabled) = rememberPreference(PureBlackKey, defaultValue = false)
    val palette =
        remember(colorScheme, useDarkTheme, pureBlackEnabled) {
            LoginPalette.from(colorScheme, useDarkTheme, pureBlackEnabled)
        }

    val accountSettingsViewModel: AccountSettingsViewModel = hiltViewModel()

    // Credentials template for the advanced token editor (mirrors Account settings).
    val (innerTubeCookiePref, _) = rememberPreference(InnerTubeCookieKey, "")
    val (visitorDataPref, _) = rememberPreference(VisitorDataKey, "")
    val (dataSyncIdPref, _) = rememberPreference(DataSyncIdKey, "")
    val (accountNamePref, _) = rememberPreference(AccountNameKey, "")
    val (accountEmailPref, _) = rememberPreference(AccountEmailKey, "")
    val (accountChannelHandlePref, _) = rememberPreference(AccountChannelHandleKey, "")
    val (rememberCredentials, setRememberCredentials) = rememberPreference(LoginRememberCredentialsKey, true)

    fun completeLogin(onClose: () -> Unit) {
        if (isCompletingLogin) return

        isCompletingLogin = true
        coroutineScope.launch {
            val currentCookie = CookieManager.getInstance().getCookie("https://music.youtube.com").orEmpty()
            if (currentCookie.isBlank()) {
                Timber.d("Login: No YouTube Music cookie found on close, leaving login screen")
                isCompletingLogin = false
                onClose()
                return@launch
            }

            // Save extracted values from the WebView before validating
            val savedVisitorData = visitorDataFromWeb
            val savedDataSyncId = dataSyncIdFromWeb

            // Initialize YouTube object with selected authentication data
            YouTube.cookie = currentCookie
            YouTube.dataSyncId = savedDataSyncId
            YouTube.visitorData = savedVisitorData

            Timber.d("Login: Manual close detected, validating selected account...")

            YouTube
                .accountInfo()
                .onSuccess { info ->
                    Timber.d("Login: Successfully logged in as ${info.name}, restarting app...")

                    // Clean up WebView
                    webView?.apply {
                        stopLoading()
                        clearHistory()
                        clearCache(true)
                        clearFormData()
                    }

                    // Save ALL credentials atomically to DataStore, then restart the app.
                    // This replicates the exact token login pattern (saveTokenAndRestart) that
                    // works reliably: write atomically, then start the
                    // launch intent and exit the process so all services reinitialize cleanly.
                    val saved = withContext(Dispatchers.IO) {
                        context.safeDataStoreEdit { settings ->
                            settings[InnerTubeCookieKey] = currentCookie
                            settings[VisitorDataKey] = savedVisitorData
                            settings[DataSyncIdKey] = savedDataSyncId
                            settings[AccountNameKey] = info.name
                            settings[AccountEmailKey] = info.email.orEmpty()
                            settings[AccountChannelHandleKey] = info.channelHandle.orEmpty()
                        }
                    }

                    if (!saved) {
                        Timber.e("Login: Failed to persist account data")
                        isCompletingLogin = false
                        return@onSuccess
                    }

                    withContext(Dispatchers.Main) {
                        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
                        intent?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                        context.startActivity(intent)
                        Runtime.getRuntime().exit(0)
                    }
                }.onFailure {
                    Timber.e(it, "Login: Authentication validation failed after manual close")
                    reportException(it)
                    isCompletingLogin = false
                    onClose()
                }
        }
    }

    if (!showWebView) {
        LoginWelcomeContent(
            palette = palette,
            isDarkTheme = useDarkTheme,
            rememberCredentials = rememberCredentials,
            onRememberChange = setRememberCredentials,
            onBack = { completeLogin(navController::navigateUp) },
            onBackLong = { completeLogin(navController::backToMain) },
            onToggleTheme = { setDarkTheme(if (useDarkTheme) DarkMode.OFF else DarkMode.ON) },
            onGoogleSignIn = { showWebView = true },
            onTokenSignIn = { showTokenEditor = true },
            onSubmitToken = { cookie, visitorData ->
                accountSettingsViewModel.saveTokenAndRestart(
                    context = context,
                    cookie = cookie,
                    visitorData = visitorData.ifEmpty { visitorDataPref },
                    dataSyncId = dataSyncIdPref,
                    accountName = accountNamePref,
                    accountEmail = accountEmailPref,
                    accountChannelHandle = accountChannelHandlePref,
                )
            },
        )

        BackHandler {
            completeLogin(navController::navigateUp)
        }
    } else {
        Column(
            modifier =
                Modifier
                    .windowInsetsPadding(LocalPlayerAwareWindowInsets.current)
                    .fillMaxSize(),
        ) {
            TopAppBar(
                title = { Text(stringResource(R.string.login)) },
                navigationIcon = {
                    IconButton(
                        onClick = { completeLogin(navController::navigateUp) },
                        onLongClick = { completeLogin(navController::backToMain) },
                    ) {
                        Icon(
                            painterResource(R.drawable.arrow_back),
                            contentDescription = null,
                        )
                    }
                },
                windowInsets = WindowInsets(0.dp),
            )

            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { webViewContext ->
                        WebView(webViewContext).apply {
                            // Match the page backdrop to the theme so a slow network never
                            // shows a jarring blank white flash in dark mode.
                            setBackgroundColor(palette.bgTop.toArgb())
                            webViewClient =
                                object : WebViewClient() {
                                    override fun onPageFinished(
                                        view: WebView,
                                        url: String?,
                                    ) {
                                        loadUrl("javascript:Android.onRetrieveVisitorData(window.yt.config_.VISITOR_DATA)")
                                        loadUrl("javascript:Android.onRetrieveDataSyncId(window.yt.config_.DATASYNC_ID)")

                                        // Auto-detect login completion: when the WebView lands on
                                        // music.youtube.com with a valid cookie, complete the login.
                                        if (url?.contains("music.youtube.com") == true &&
                                            !isCompletingLogin &&
                                            CookieManager.getInstance().getCookie("https://music.youtube.com").orEmpty()
                                                .isNotBlank()
                                        ) {
                                            Timber.d("Login: Detected authenticated session on music.youtube.com, completing login...")
                                            completeLogin(navController::navigateUp)
                                        }
                                    }
                                }
                            webChromeClient =
                                object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        loadProgress = newProgress
                                    }
                                }
                            settings.apply {
                                javaScriptEnabled = true
                                setSupportZoom(true)
                                builtInZoomControls = true
                                displayZoomControls = false
                            }
                            addJavascriptInterface(
                                object {
                                    @JavascriptInterface
                                    fun onRetrieveVisitorData(newVisitorData: String?) {
                                        if (newVisitorData != null) {
                                            visitorDataFromWeb = newVisitorData
                                        }
                                    }

                                    @JavascriptInterface
                                    fun onRetrieveDataSyncId(newDataSyncId: String?) {
                                        if (newDataSyncId != null) {
                                            dataSyncIdFromWeb = newDataSyncId.substringBefore("||")
                                        }
                                    }
                                },
                                "Android",
                            )
                            webView = this
                            loadUrl("https://accounts.google.com/ServiceLogin?continue=https%3A%2F%2Fmusic.youtube.com")
                        }
                    },
                )

                // Visible progress while Google's page loads — no dead blank screen.
                if (loadProgress in 1..99) {
                    LinearProgressIndicator(
                        progress = { loadProgress / 100f },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter),
                    )
                }
            }
        }

        BackHandler {
            val currentWebView = webView
            if (currentWebView?.canGoBack() == true) {
                currentWebView.goBack()
            } else {
                completeLogin(navController::navigateUp)
            }
        }
    }

    if (showTokenEditor) {
        val text = """
            ***INNERTUBE COOKIE*** =$innerTubeCookiePref
            ***VISITOR DATA*** =$visitorDataPref
            ***DATASYNC ID*** =$dataSyncIdPref
            ***ACCOUNT NAME*** =$accountNamePref
            ***ACCOUNT EMAIL*** =$accountEmailPref
            ***ACCOUNT CHANNEL HANDLE*** =$accountChannelHandlePref
        """.trimIndent()

        TextFieldDialog(
            initialTextFieldValue = TextFieldValue(text),
            onDone = { data ->
                var cookie = ""
                var visitorDataValue = ""
                var dataSyncIdValue = ""
                var accountNameValue = ""
                var accountEmailValue = ""
                var accountChannelHandleValue = ""

                data.split("\n").forEach {
                    when {
                        it.startsWith("***INNERTUBE COOKIE*** =") -> cookie = it.substringAfter("=")
                        it.startsWith("***VISITOR DATA*** =") -> visitorDataValue = it.substringAfter("=")
                        it.startsWith("***DATASYNC ID*** =") -> dataSyncIdValue = it.substringAfter("=")
                        it.startsWith("***ACCOUNT NAME*** =") -> accountNameValue = it.substringAfter("=")
                        it.startsWith("***ACCOUNT EMAIL*** =") -> accountEmailValue = it.substringAfter("=")
                        it.startsWith("***ACCOUNT CHANNEL HANDLE*** =") -> accountChannelHandleValue = it.substringAfter("=")
                    }
                }
                // Write all credentials atomically to DataStore and wait for completion
                // before restarting, preventing the race condition where the process
                // would be killed before async DataStore coroutines finished writing.
                accountSettingsViewModel.saveTokenAndRestart(
                    context = context,
                    cookie = cookie,
                    visitorData = visitorDataValue,
                    dataSyncId = dataSyncIdValue,
                    accountName = accountNameValue,
                    accountEmail = accountEmailValue,
                    accountChannelHandle = accountChannelHandleValue,
                )
            },
            onDismiss = { showTokenEditor = false },
            singleLine = false,
            maxLines = 20,
            isInputValid = { fullText ->
                // Extract the cookie value from the formatted template line,
                // then validate it separately — avoids the bug where parseCookieString
                // received the entire multi-line template and failed to find "SAPISID"
                // as a key because the "***INNERTUBE COOKIE*** =" prefix shadowed it.
                val cookieLine = fullText.lines()
                    .find { it.startsWith("***INNERTUBE COOKIE*** =") }
                val cookieValue = cookieLine?.substringAfter("***INNERTUBE COOKIE*** =")?.trim() ?: ""
                cookieValue.isNotEmpty() && "SAPISID" in parseCookieString(cookieValue)
            },
            extraContent = {
                Spacer(Modifier.height(8.dp))
                InfoLabel(text = stringResource(R.string.token_adv_login_description))
            },
        )
    }
}
