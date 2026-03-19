package com.example.mhealth

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.GoogleAuthProvider

class LoginActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var googleSignInClient: GoogleSignInClient
    private val RC_SIGN_IN = 9001

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        auth = FirebaseAuth.getInstance()

        // 1. SETUP GOOGLE SIGN IN
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(getString(R.string.default_web_client_id))
            .requestEmail()
            .build()
        googleSignInClient = GoogleSignIn.getClient(this, gso)

        // UI Components
        val etEmail = findViewById<EditText>(R.id.etEmail)
        val etPassword = findViewById<EditText>(R.id.etPassword)
        val btnLogin = findViewById<Button>(R.id.btnLogin)
        val btnRegister = findViewById<Button>(R.id.btnRegister)
        val tvForgot = findViewById<TextView>(R.id.tvForgotPassword)
        val btnGoogle = findViewById<LinearLayout>(R.id.btnGoogleSignIn)
        val btnSkip = findViewById<TextView>(R.id.btnContinueSkip)

        // --- GOOGLE LOGIN ---
        btnGoogle.setOnClickListener {
            val signInIntent = googleSignInClient.signInIntent
            startActivityForResult(signInIntent, RC_SIGN_IN)
        }

        // --- SKIP / CONTINUE WITHOUT LOGIN ---
        btnSkip.setOnClickListener {
            setLoginSkipped(true)
            goToMainApp()
        }

        // --- REGISTER (New User) ---
        btnRegister.setOnClickListener {
            val email = etEmail.text.toString().trim()
            val pass = etPassword.text.toString().trim()

            if (email.isEmpty() || pass.isEmpty()) {
                Toast.makeText(this, "Please enter email & password", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            auth.createUserWithEmailAndPassword(email, pass)
                .addOnSuccessListener {
                    auth.currentUser?.sendEmailVerification()
                    Toast.makeText(this, "Account Created! Verify your email.", Toast.LENGTH_LONG).show()
                    auth.signOut()
                }
                .addOnFailureListener { e ->
                    Toast.makeText(this, "Error: ${e.message}", Toast.LENGTH_LONG).show()
                }
        }

        // --- LOGIN (Existing User) ---
        btnLogin.setOnClickListener {
            val email = etEmail.text.toString().trim()
            val pass = etPassword.text.toString().trim()

            if (email.isEmpty() || pass.isEmpty()) {
                Toast.makeText(this, "Enter email and password", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            auth.signInWithEmailAndPassword(email, pass)
                .addOnSuccessListener {
                    val user = auth.currentUser
                    if (user != null && user.isEmailVerified) {
                        setLoginSkipped(false)
                        goToMainApp()
                    } else {
                        Toast.makeText(this, "Please verify your email first!", Toast.LENGTH_LONG).show()
                        auth.signOut()
                    }
                }
                .addOnFailureListener { e ->
                    val errorCode = (e as? FirebaseAuthException)?.errorCode
                    val errorMessage = when {
                        // Email not found logic updated to "Email not registered"
                        e is FirebaseAuthInvalidUserException || errorCode == "ERROR_USER_NOT_FOUND" || errorCode == "user-not-found" -> 
                            "Email not registered"
                        
                        // Wrong password
                        e is FirebaseAuthInvalidCredentialsException || errorCode == "ERROR_WRONG_PASSWORD" || errorCode == "wrong-password" -> 
                            "Invalid password"

                        // Fallback for when protection is still ON or other credential issues
                        errorCode == "invalid-credential" ->
                            "Email not registered or invalid password"

                        else -> "Login Failed: ${e.message}"
                    }
                    Toast.makeText(this, errorMessage, Toast.LENGTH_LONG).show()
                }
        }

        // --- FORGOT PASSWORD ---
        tvForgot.setOnClickListener {
            showForgotPasswordDialog()
        }
    }

    private fun showForgotPasswordDialog() {
        val etEmail = findViewById<EditText>(R.id.etEmail)
        val currentEmail = etEmail.text.toString().trim()

        val input = EditText(this)
        input.setText(currentEmail)
        input.hint = "Email Address"
        input.setPadding(50, 40, 50, 40)

        AlertDialog.Builder(this)
            .setTitle("Reset Password")
            .setMessage("Enter your email to receive a reset link:")
            .setView(input)
            .setPositiveButton("Send") { _, _ ->
                val email = input.text.toString().trim()
                if (email.isNotEmpty()) {
                    auth.sendPasswordResetEmail(email)
                        .addOnSuccessListener {
                            Toast.makeText(this, "Reset link sent to $email", Toast.LENGTH_LONG).show()
                        }
                        .addOnFailureListener {
                            Toast.makeText(this, "Error: ${it.message}", Toast.LENGTH_LONG).show()
                        }
                } else {
                    Toast.makeText(this, "Please enter email", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun setLoginSkipped(skipped: Boolean) {
        val prefs = getSharedPreferences("mHealth_Auth", Context.MODE_PRIVATE)
        prefs.edit().putBoolean("login_skipped", skipped).apply()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == RC_SIGN_IN) {
            val task = GoogleSignIn.getSignedInAccountFromIntent(data)
            try {
                val account = task.getResult(ApiException::class.java)
                firebaseAuthWithGoogle(account.idToken!!)
            } catch (e: ApiException) {
                Toast.makeText(this, "Google Sign In Failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun firebaseAuthWithGoogle(idToken: String) {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        auth.signInWithCredential(credential)
            .addOnSuccessListener {
                setLoginSkipped(false)
                goToMainApp()
            }
            .addOnFailureListener {
                Toast.makeText(this, "Auth Failed.", Toast.LENGTH_SHORT).show()
            }
    }

    private fun goToMainApp() {
        startActivity(Intent(this, DashboardActivity::class.java))
        finish()
    }

    override fun onStart() {
        super.onStart()
        
        // Check if we were explicitly sent here from Profile to login
        val fromProfile = intent.getBooleanExtra("from_profile", false)
        Log.d("LoginActivity", "onStart: fromProfile = $fromProfile")
        
        if (fromProfile) {
            // Stay on Login page, don't auto-redirect
            return
        }

        val prefs = getSharedPreferences("mHealth_Auth", Context.MODE_PRIVATE)
        val skipped = prefs.getBoolean("login_skipped", false)
        val user = auth.currentUser
        
        Log.d("LoginActivity", "onStart: skipped = $skipped, userVerified = ${user?.isEmailVerified}")

        if (skipped || (user != null && user.isEmailVerified)) {
            goToMainApp()
        }
    }
}
