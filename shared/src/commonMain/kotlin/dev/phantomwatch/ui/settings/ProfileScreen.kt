package dev.phantomwatch.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import dev.phantomwatch.res.*
import dev.phantomwatch.ui.ConfirmDialog
import dev.phantomwatch.ui.PlatformBackHandler
import dev.phantomwatch.ui.WorkSans
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val AvatarSize = 120.dp
private val ProfileText = Color(0xFFEEF0ED)
private val ProfileLabel = Color(0xFFA6A9A3)
private val ProfileLine = SettingsHairline
private val ProfileSage = Color(0xFFB8C5AE)
private val ProfileInitials = Color(0xFF3B4936)
private val ProfileBadge = SettingsSurface
private val ProfileBadgeInk = SettingsText
private val ProfileField = SettingsSurface
private val ProfileFieldEdge = SettingsHairline
private val ProfileFieldText = SettingsText
private val ProfileButton = SettingsTile
private val ProfileButtonText = SettingsText

@Composable
fun ProfileScreen(
    name: String,
    subtitle: String?,
    picture: String?,
    avatar: ImageBitmap?,
    anonymous: Boolean,
    busy: Boolean,
    error: String?,
    onSaveName: (String, (Boolean) -> Unit) -> Unit,
    onClose: () -> Unit,
    onPickAvatar: () -> Unit,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
) {
    var confirmLogout by remember { mutableStateOf(false) }
    var nameDraft by remember(name) { mutableStateOf(name) }
    val focus = LocalFocusManager.current
    val pickAvatar = { focus.clearFocus(); onPickAvatar() }
    val closeWithSave = {
        val next = nameDraft.trim()
        if (busy) Unit
        else if (next.isNotEmpty() && next != name) {
            onSaveName(next) { ok -> if (ok) onClose() }
        } else onClose()
    }
    PlatformBackHandler(enabled = true, onBack = closeWithSave)
    val initials = remember(name) {
        name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2)
            .joinToString("") { it.first().uppercase() }.ifEmpty { "?" }
    }
    Box(
        Modifier.fillMaxSize().background(SettingsCanvas).windowInsetsPadding(WindowInsets.safeDrawing)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { focus.clearFocus() },
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier.fillMaxSize().widthIn(max = 600.dp).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 8.dp, end = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BackButton(closeWithSave)
                Text(
                    stringResource(Res.string.you_profile_title), color = SettingsText,
                    fontFamily = WorkSans, fontSize = 24.sp, fontWeight = FontWeight.SemiBold,
                )
            }
            if (anonymous) {
                Spacer(Modifier.height(40.dp))
                Box(
                    Modifier.size(AvatarSize).clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = pickAvatar,
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (avatar != null) {
                        Image(
                            avatar, contentDescription = null, contentScale = ContentScale.Fit,
                            modifier = Modifier.size(AvatarSize),
                        )
                    } else {
                        Image(
                            painter = painterResource(Res.drawable.anonymous_avatar),
                            contentDescription = null, contentScale = ContentScale.Fit,
                            modifier = Modifier.size(AvatarSize),
                        )
                    }
                    Box(
                        Modifier.align(Alignment.BottomEnd).offset(x = 6.dp, y = 4.dp)
                            .size(30.dp).clip(CircleShape).background(ProfileBadge)
                            .border(3.dp, SettingsCanvas, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(Res.drawable.ic_pen), contentDescription = null,
                            tint = ProfileBadgeInk, modifier = Modifier.size(15.dp),
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    name, color = SettingsText, fontFamily = WorkSans, fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(43.dp))
                Box(Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(1.dp).background(ProfileLine))
                Spacer(Modifier.height(27.dp))
                Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                    SignInButton(busy, onSignIn)
                    if (error != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            error, color = SettingsError, fontFamily = WorkSans, fontSize = 12.sp,
                            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (subtitle != null) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            subtitle, color = SettingsText2, fontFamily = WorkSans, fontSize = 13.sp,
                            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            } else {
                Spacer(Modifier.height(69.dp))
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.size(AvatarSize).clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = pickAvatar,
                        ),
                    ) {
                        Box(Modifier.matchParentSize(), contentAlignment = Alignment.Center) {
                            if (avatar != null) {
                                Image(
                                    avatar, contentDescription = null, contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(AvatarSize),
                                )
                            } else if (picture != null) {
                                AsyncImage(
                                    model = picture, contentDescription = null, contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(AvatarSize).clip(CircleShape),
                                )
                            } else {
                                Box(
                                    Modifier.size(AvatarSize).clip(RoundedCornerShape(27.dp)).background(ProfileSage),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        initials, color = ProfileInitials, fontSize = 34.sp,
                                        fontWeight = FontWeight.Medium, letterSpacing = (-2).sp,
                                        modifier = Modifier.offset(x = (-2).dp),
                                    )
                                }
                            }
                        }
                        Box(
                            Modifier.align(Alignment.BottomEnd).offset(x = 6.dp, y = 4.dp)
                                .size(30.dp).clip(CircleShape).background(ProfileBadge)
                                .border(3.dp, SettingsCanvas, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(Res.drawable.ic_pen), contentDescription = null,
                                tint = ProfileBadgeInk, modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(25.dp))
                    Text(
                        name, color = ProfileText, fontFamily = WorkSans, fontSize = 25.sp,
                        fontWeight = FontWeight.Medium, letterSpacing = (-0.8).sp,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(43.dp))
                    Box(Modifier.fillMaxWidth().height(1.dp).background(ProfileLine))
                    Spacer(Modifier.height(27.dp))
                    ProfileField(
                        stringResource(Res.string.you_profile_full_name), nameDraft,
                        editable = !busy, onValueChange = { nameDraft = it },
                    )
                    Spacer(Modifier.height(21.dp))
                    if (error != null) {
                        Text(
                            error, color = SettingsError, fontFamily = WorkSans, fontSize = 12.sp,
                            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    ProfileField(
                        stringResource(Res.string.you_profile_email_address), subtitle.orEmpty(),
                        trailing = {
                            Icon(
                                painterResource(Res.drawable.ic_lock_filled), contentDescription = null,
                                tint = ProfileLabel, modifier = Modifier.size(13.dp),
                            )
                        },
                    )
                    Spacer(Modifier.height(32.dp))
                    Row(
                        Modifier.fillMaxWidth().height(51.dp).clip(CircleShape)
                            .background(ProfileButton)
                            .border(1.dp, SettingsHairline, CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { confirmLogout = true },
                            ),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            painter = painterResource(Res.drawable.ic_row_logout), contentDescription = null,
                            tint = ProfileButtonText, modifier = Modifier.size(19.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            stringResource(Res.string.you_profile_logout), color = ProfileButtonText,
                            fontFamily = WorkSans, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
        if (confirmLogout) {
            ConfirmDialog(
                title = stringResource(Res.string.you_logout_title),
                body = stringResource(Res.string.you_profile_logout_note),
                cancel = stringResource(Res.string.common_cancel),
                confirm = stringResource(Res.string.you_profile_logout),
                showLogo = false,
                onCancel = { confirmLogout = false },
                onConfirm = {
                    confirmLogout = false
                    onSignOut()
                },
            )
        }
    }
}

@Composable
private fun ProfileField(
    label: String,
    value: String,
    editable: Boolean = false,
    trailing: @Composable (() -> Unit)? = null,
    onValueChange: ((String) -> Unit)? = null,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                label, color = ProfileLabel, fontFamily = WorkSans, fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
            if (trailing != null) {
                Spacer(Modifier.width(5.dp))
                trailing()
            }
        }
        Spacer(Modifier.height(9.dp))
        Box(
            Modifier.fillMaxWidth().height(54.dp).clip(CircleShape)
                .background(ProfileField).border(1.dp, ProfileFieldEdge, CircleShape),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (editable) {
                CompositionLocalProvider(
                    LocalTextSelectionColors provides TextSelectionColors(
                        handleColor = SettingsAccent,
                        backgroundColor = SettingsAccent.copy(alpha = 0.35f),
                    ),
                ) {
                    TextField(
                        value = value,
                        onValueChange = { text -> if (text.length <= 40) onValueChange?.invoke(text) },
                        singleLine = true,
                        textStyle = TextStyle(fontFamily = WorkSans, fontSize = 13.sp, color = ProfileFieldText),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            cursorColor = SettingsAccent,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else {
                Text(
                    value, color = ProfileFieldText, fontFamily = WorkSans, fontSize = 13.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 17.dp),
                )
            }
        }
    }
}
