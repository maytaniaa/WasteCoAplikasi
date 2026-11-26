package com.example.wastecoaplikasi.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.wastecoaplikasi.data.UserEntity
import com.example.wastecoaplikasi.data.WasteCoDatabase
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val scaleAnim = remember { Animatable(0.85f) }
    val alphaAnim = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        scaleAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing)
        )
    }

    LaunchedEffect(Unit) {
        alphaAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 600)
        )
        delay(1200)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF7F5EC)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .scale(scaleAnim.value)
                .alpha(alphaAnim.value),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            WasteCoDetailedLogo(logoSize = 150.dp)
            Spacer(modifier = Modifier.height(18.dp))
            WasteCoTitleText(fontSize = 36.sp)
        }
    }
}

@Composable
fun AuthScreen(onLoginSuccess: (String, String) -> Unit) {
    val context = LocalContext.current
    val dao = remember { WasteCoDatabase.getDatabase(context).wasteCoDao() }
    val coroutineScope = rememberCoroutineScope()

    var isLoginTab by remember { mutableStateOf(true) }
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var isErrorFeedback by remember { mutableStateOf(false) }
    var showForgotDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF7F5EC))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        WasteCoDetailedLogo(logoSize = 105.dp)
        Spacer(modifier = Modifier.height(8.dp))
        WasteCoTitleText(fontSize = 26.sp)

        Spacer(modifier = Modifier.height(24.dp))

        // Segmented Control Login / Sign Up
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(50))
                .background(Color(0xFFA7BFA2))
                .padding(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(if (isLoginTab) ForestGreen else Color.Transparent)
                    .clickable {
                        isLoginTab = true
                        feedbackMessage = null
                    }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Login",
                    color = if (isLoginTab) Color.White else DarkText,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(if (!isLoginTab) ForestGreen else Color.Transparent)
                    .clickable {
                        isLoginTab = false
                        feedbackMessage = null
                    }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Sign Up",
                    color = if (!isLoginTab) Color.White else DarkText,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Input Nama Lengkap (Muncul khusus saat Sign Up)
        if (!isLoginTab) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Nama Lengkap",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = DarkText,
                    modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                )
                OutlinedTextField(
                    value = fullName,
                    onValueChange = {
                        fullName = it
                        feedbackMessage = null
                    },
                    placeholder = { Text("Masukkan nama Anda", color = Color.LightGray) },
                    leadingIcon = { Icon(Icons.Outlined.Badge, contentDescription = null, tint = DarkText) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White,
                        focusedBorderColor = ForestGreen,
                        unfocusedBorderColor = ForestGreen
                    )
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        // Input Email
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Email",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = DarkText,
                modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
            )
            OutlinedTextField(
                value = email,
                onValueChange = {
                    email = it
                    feedbackMessage = null
                },
                placeholder = { Text("qwerty@gmail.com", color = Color.LightGray) },
                leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null, tint = DarkText) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    focusedBorderColor = ForestGreen,
                    unfocusedBorderColor = ForestGreen
                )
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Input Password
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Password",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = DarkText,
                modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
            )
            OutlinedTextField(
                value = password,
                onValueChange = {
                    password = it
                    feedbackMessage = null
                },
                placeholder = { Text("123abc_", color = Color.LightGray) },
                leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null, tint = DarkText) },
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                            contentDescription = "Toggle Password",
                            tint = DarkText
                        )
                    }
                },
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    focusedBorderColor = ForestGreen,
                    unfocusedBorderColor = ForestGreen
                )
            )

            if (isLoginTab) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, end = 4.dp),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Text(
                        text = "Forgot Password?",
                        fontSize = 11.sp,
                        color = DarkText,
                        textDecoration = TextDecoration.Underline,
                        modifier = Modifier.clickable { showForgotDialog = true }
                    )
                }
            }
        }

        // Pesan Validasi / Status Database
        feedbackMessage?.let { msg ->
            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isErrorFeedback) AlertRed.copy(alpha = 0.15f) else SoftSageCard,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = msg,
                    color = if (isErrorFeedback) Color(0xFFB3261E) else ForestGreen,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Tombol Utama Login / Sign Up
        Button(
            onClick = {
                val cleanEmail = email.trim()
                val cleanPassword = password.trim()
                val cleanName = fullName.trim()

                if (cleanEmail.isEmpty() || cleanPassword.isEmpty()) {
                    isErrorFeedback = true
                    feedbackMessage = "Email dan password tidak boleh kosong."
                    return@Button
                }

                coroutineScope.launch {
                    if (isLoginTab) {
                        // PROSES LOGIN: Cek ke Room Database
                        val existingUser = dao.getUserByEmail(cleanEmail)
                        if (existingUser == null) {
                            isErrorFeedback = true
                            feedbackMessage = "Akun belum terdaftar. Silakan pindah ke tab Sign Up terlebih dahulu."
                        } else {
                            val verifiedUser = dao.loginUser(cleanEmail, cleanPassword)
                            if (verifiedUser != null) {
                                isErrorFeedback = false
                                feedbackMessage = null
                                onLoginSuccess(verifiedUser.fullName, verifiedUser.email)
                            } else {
                                isErrorFeedback = true
                                feedbackMessage = "Password salah. Silakan coba lagi."
                            }
                        }
                    } else {
                        // PROSES SIGN UP: Simpan user baru ke Room Database
                        if (cleanName.isEmpty()) {
                            isErrorFeedback = true
                            feedbackMessage = "Nama lengkap wajib diisi saat mendaftar."
                            return@launch
                        }

                        val alreadyRegistered = dao.getUserByEmail(cleanEmail)
                        if (alreadyRegistered != null) {
                            isErrorFeedback = true
                            feedbackMessage = "Email ini sudah terdaftar. Silakan langsung Login."
                        } else {
                            dao.registerUser(
                                UserEntity(
                                    email = cleanEmail,
                                    password = cleanPassword,
                                    fullName = cleanName.replaceFirstChar { it.uppercase() }
                                )
                            )
                            // Pindah otomatis ke tab Login setelah berhasil daftar
                            isLoginTab = true
                            password = ""
                            isErrorFeedback = false
                            feedbackMessage = "Pendaftaran berhasil! Silakan login menggunakan akun yang baru dibuat."
                        }
                    }
                }
            },
            modifier = Modifier
                .width(210.dp)
                .height(46.dp)
                .shadow(4.dp, RoundedCornerShape(50)),
            colors = ButtonDefaults.buttonColors(containerColor = AmberGold),
            shape = RoundedCornerShape(50)
        ) {
            Text(
                text = if (isLoginTab) "Login" else "Sign Up",
                color = DarkText,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp
            )
        }
    }

    // Dialog Lupa Password (Cek Email di Database)
    if (showForgotDialog) {
        var recoveredPassword by remember { mutableStateOf<String?>(null) }

        LaunchedEffect(showForgotDialog) {
            val user = dao.getUserByEmail(email.trim())
            recoveredPassword = user?.password
        }

        AlertDialog(
            onDismissRequest = { showForgotDialog = false },
            containerColor = Color.White,
            title = { Text("Pemulihan Akun", fontWeight = FontWeight.Bold, color = ForestGreen) },
            text = {
                if (recoveredPassword != null) {
                    Text("Akun ditemukan untuk ${email.trim()}.\nPassword terdaftar Anda adalah: $recoveredPassword")
                } else {
                    Text("Email '${email.trim().ifBlank { "-" }}' belum terdaftar di sistem. Silakan lakukan Sign Up terlebih dahulu.")
                }
            },
            confirmButton = {
                Button(
                    onClick = { showForgotDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = ForestGreen)
                ) {
                    Text("Mengerti", color = Color.White)
                }
            }
        )
    }
}

// ==========================================
// KOMPONEN LOGO & JUDUL WASTECO
// ==========================================

@Composable
private fun WasteCoDetailedLogo(logoSize: Dp) {
    Box(modifier = Modifier.size(logoSize)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .shadow(5.dp, CircleShape)
                .clip(CircleShape)
                .background(Color(0xFFA7BFA2))
                .border(3.5.dp, Color(0xFF395638), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                drawArc(
                    color = Color(0xFF0E110E),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = Offset(w * 0.25f, h * 0.80f),
                    size = Size(w * 0.50f, h * 0.28f)
                )

                val stemPath = Path().apply {
                    moveTo(w * 0.50f, h * 0.82f)
                    quadraticTo(w * 0.48f, h * 0.56f, w * 0.53f, h * 0.42f)
                }
                drawPath(
                    path = stemPath,
                    color = Color(0xFF0E110E),
                    style = Stroke(width = w * 0.032f, cap = StrokeCap.Round)
                )

                val leftLeaf = Path().apply {
                    moveTo(w * 0.50f, h * 0.56f)
                    cubicTo(w * 0.24f, h * 0.56f, w * 0.22f, h * 0.34f, w * 0.25f, h * 0.32f)
                    cubicTo(w * 0.42f, h * 0.30f, w * 0.50f, h * 0.44f, w * 0.50f, h * 0.56f)
                    close()
                }
                drawPath(path = leftLeaf, color = Color(0xFF0E110E))

                val rightLeaf = Path().apply {
                    moveTo(w * 0.51f, h * 0.48f)
                    cubicTo(w * 0.53f, h * 0.35f, w * 0.65f, h * 0.28f, w * 0.76f, h * 0.31f)
                    cubicTo(w * 0.77f, h * 0.44f, w * 0.66f, h * 0.52f, w * 0.51f, h * 0.48f)
                    close()
                }
                drawPath(path = rightLeaf, color = Color(0xFF0E110E))
            }
        }

        Box(
            modifier = Modifier
                .size(logoSize * 0.30f)
                .align(Alignment.TopEnd)
                .offset(x = (-2).dp, y = 3.dp)
                .shadow(3.dp, CircleShape)
                .clip(CircleShape)
                .background(Color(0xFFD89B48)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Sync,
                contentDescription = "Cycle Icon",
                tint = Color(0xFF0E110E),
                modifier = Modifier.size(logoSize * 0.18f)
            )
        }
    }
}

@Composable
private fun WasteCoTitleText(fontSize: TextUnit) {
    Text(
        text = buildAnnotatedString {
            withStyle(
                SpanStyle(
                    color = Color(0xFF395638),
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif
                )
            ) {
                append("Waste")
            }
            withStyle(
                SpanStyle(
                    color = Color(0xFF9AB295),
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif
                )
            ) {
                append("Co")
            }
        },
        fontSize = fontSize,
        letterSpacing = 0.5.sp
    )
}