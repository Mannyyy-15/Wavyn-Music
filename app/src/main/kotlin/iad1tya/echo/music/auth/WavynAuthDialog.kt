package iad1tya.echo.music.auth

import android.app.Activity
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun WavynAuthDialog(
    onDismiss: () -> Unit,
    onSuccess: () -> Unit = onDismiss,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()

    var tabIndex by remember { mutableIntStateOf(0) } // 0 = Email, 1 = Phone
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isSignUp by remember { mutableStateOf(false) }

    var phoneNumber by remember { mutableStateOf("+91") }
    var otpCode by remember { mutableStateOf("") }
    var verificationId by remember { mutableStateOf<String?>(null) }

    var isBusy by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = "Wavyn Account",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TabRow(selectedTabIndex = tabIndex) {
                    Tab(
                        selected = tabIndex == 0,
                        onClick = {
                            tabIndex = 0
                            errorMessage = null
                        },
                        text = { Text("Email") },
                    )
                    Tab(
                        selected = tabIndex == 1,
                        onClick = {
                            tabIndex = 1
                            errorMessage = null
                        },
                        text = { Text("Phone") },
                    )
                }

                if (tabIndex == 0) {
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            enabled = !isBusy,
                            onClick = { isSignUp = !isSignUp },
                        ) {
                            Text(if (isSignUp) "Have an account? Sign in" else "New here? Create account")
                        }
                    }
                    Button(
                        enabled = !isBusy && email.isNotBlank() && password.length >= 6,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        onClick = {
                            isBusy = true
                            errorMessage = null
                            scope.launch {
                                val result = if (isSignUp) {
                                    WavynFirebaseAuthManager.signUpWithEmail(email, password)
                                } else {
                                    WavynFirebaseAuthManager.signInWithEmail(email, password)
                                }
                                isBusy = false
                                result.onSuccess {
                                    Toast.makeText(context, "Signed in!", Toast.LENGTH_SHORT).show()
                                    onSuccess()
                                }.onFailure { err ->
                                    errorMessage = err.message ?: "Authentication failed"
                                }
                            }
                        },
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Text(if (isSignUp) "Create account" else "Sign in")
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = phoneNumber,
                        onValueChange = { phoneNumber = it },
                        label = { Text("Phone number") },
                        placeholder = { Text("+919876543210") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        enabled = verificationId == null && !isBusy,
                    )
                    if (verificationId == null) {
                        Button(
                            enabled = !isBusy && phoneNumber.trim().length >= 8 && activity != null,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            onClick = {
                                val act = activity ?: return@Button
                                isBusy = true
                                errorMessage = null
                                WavynFirebaseAuthManager.sendPhoneOtp(
                                    activity = act,
                                    phoneNumber = phoneNumber,
                                    onCodeSent = { verId ->
                                        isBusy = false
                                        verificationId = verId
                                        Toast.makeText(context, "OTP sent", Toast.LENGTH_SHORT).show()
                                    },
                                    onVerified = {
                                        isBusy = false
                                        Toast.makeText(context, "Phone verified!", Toast.LENGTH_SHORT).show()
                                        onSuccess()
                                    },
                                    onError = { msg ->
                                        isBusy = false
                                        errorMessage = msg
                                    },
                                )
                            },
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Text("Send OTP")
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = otpCode,
                            onValueChange = { otpCode = it.filter(Char::isDigit).take(6) },
                            label = { Text("6-digit OTP") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                enabled = !isBusy,
                                modifier = Modifier.weight(1f),
                                onClick = { verificationId = null; otpCode = "" },
                            ) {
                                Text("Change")
                            }
                            Button(
                                enabled = !isBusy && otpCode.length == 6,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    val verId = verificationId ?: return@Button
                                    isBusy = true
                                    errorMessage = null
                                    scope.launch {
                                        val result = WavynFirebaseAuthManager.verifyPhoneOtp(verId, otpCode)
                                        isBusy = false
                                        result.onSuccess {
                                            Toast.makeText(context, "Phone verified!", Toast.LENGTH_SHORT).show()
                                            onSuccess()
                                        }.onFailure { err ->
                                            errorMessage = err.message ?: "Invalid OTP"
                                        }
                                    }
                                },
                            ) {
                                Text("Verify")
                            }
                        }
                    }
                }

                if (errorMessage != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(enabled = !isBusy, onClick = onDismiss) {
                Text("Close")
            }
        },
    )
}
