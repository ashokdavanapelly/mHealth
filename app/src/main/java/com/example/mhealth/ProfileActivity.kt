package com.example.mhealth

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.bumptech.glide.Glide
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.yalantis.ucrop.UCrop
import java.io.File

class ProfileActivity : AppCompatActivity() {

    private lateinit var imgProfile: ImageView
    private lateinit var tvUserName: TextView
    private lateinit var tvUserEmail: TextView
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore

    private val pickImage = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let {
            startCrop(it)
        }
    }

    private val cropImage = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            val resultUri = UCrop.getOutput(result.data!!)
            resultUri?.let {
                saveImageLocally(it)
            }
        } else if (result.resultCode == UCrop.RESULT_ERROR) {
            val cropError = UCrop.getError(result.data!!)
            Toast.makeText(this, "Crop error: ${cropError?.message}", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT

        setContentView(R.layout.activity_profile)

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        val rootView = findViewById<ConstraintLayout>(R.id.profileRootView)
        val btnBack = findViewById<ImageView>(R.id.btnBack)
        val tvTitle = findViewById<TextView>(R.id.tvTitle)
        imgProfile = findViewById(R.id.imgProfile)
        tvUserName = findViewById(R.id.tvUserName)
        tvUserEmail = findViewById(R.id.tvUserEmail)
        val btnEditProfile = findViewById<CardView>(R.id.btnEditProfile)

        // Make the edit profile button visible
        btnEditProfile.visibility = View.VISIBLE
        btnEditProfile.setOnClickListener {
            pickImage.launch("image/*")
        }

        ViewCompat.setOnApplyWindowInsetsListener(rootView) { _, insets ->
            val systemBarInsets = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            btnBack.updatePadding(top = systemBarInsets.top)
            tvTitle.updatePadding(top = systemBarInsets.top)
            insets
        }

        val windowInsetsController = WindowCompat.getInsetsController(window, window.decorView)
        windowInsetsController.isAppearanceLightStatusBars = false

        setupVitals()
        setupNavigation()
        setupGeneralOptions()

        updateUserUI()
        syncDataFromFirestore()

        tvUserName.setOnClickListener { showEditNameDialog() }

        btnBack.setOnClickListener {
            val intent = Intent(this, DashboardActivity::class.java)
            intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)
            startActivity(intent)
            finish()
            overridePendingTransition(0, 0)
        }
    }

    private fun startCrop(uri: Uri) {
        val destinationFileName = "profile_crop.jpg"
        val destinationUri = Uri.fromFile(File(cacheDir, destinationFileName))

        val options = UCrop.Options().apply {
            setCircleDimmedLayer(true)
            setShowCropFrame(false)
            setCompressionFormat(Bitmap.CompressFormat.JPEG)
            setCompressionQuality(90)
            setToolbarColor(Color.parseColor("#004D40"))
            setStatusBarColor(Color.parseColor("#004D40"))
            setActiveControlsWidgetColor(Color.parseColor("#004D40"))
        }

        val uCropIntent = UCrop.of(uri, destinationUri)
            .withAspectRatio(1f, 1f)
            .withMaxResultSize(1000, 1000)
            .withOptions(options)
            .getIntent(this)

        cropImage.launch(uCropIntent)
    }

    private fun saveImageLocally(imageUri: Uri) {
        val profilePrefs = getSharedPreferences("mHealth_Profile", Context.MODE_PRIVATE)
        
        // Save the URI string to local preferences
        profilePrefs.edit().putString("profile_image_uri", imageUri.toString()).apply()
        
        // Update UI immediately
        Glide.with(this)
            .load(imageUri)
            .placeholder(R.drawable.ic_user)
            .into(imgProfile)
        imgProfile.imageTintList = null
            
        Toast.makeText(this, "Profile picture updated locally!", Toast.LENGTH_SHORT).show()
    }

    override fun onResume() {
        super.onResume()
        // Refresh local UI immediately upon returning to the screen
        refreshVitalsUI()
        updateUserUI()
        // Highlight current tab in bottom nav
        highlightCurrentTab()
        // Background sync to ensure we have latest from server
        syncDataFromFirestore()
    }

    private fun highlightCurrentTab() {
        val activeColor = Color.parseColor("#004D40")
        val inactiveColor = Color.parseColor("#A0A0A0")

        val ivProfile = findViewById<ImageView>(R.id.ivProfile)
        val tvProfile = findViewById<TextView>(R.id.tvProfile)
        val ivHome = findViewById<ImageView>(R.id.ivHome)
        val tvHome = findViewById<TextView>(R.id.tvHome)
        val ivHistory = findViewById<ImageView>(R.id.ivHistory)
        val tvHistory = findViewById<TextView>(R.id.tvHistory)
        val ivAlerts = findViewById<ImageView>(R.id.ivNotifications)
        val tvAlerts = findViewById<TextView>(R.id.tvNotifications)

        // Reset others
        ivHome?.imageTintList = ColorStateList.valueOf(inactiveColor)
        tvHome?.setTextColor(inactiveColor)
        ivHistory?.imageTintList = ColorStateList.valueOf(inactiveColor)
        tvHistory?.setTextColor(inactiveColor)
        ivAlerts?.imageTintList = ColorStateList.valueOf(inactiveColor)
        tvAlerts?.setTextColor(inactiveColor)

        // Highlight Profile
        ivProfile?.imageTintList = ColorStateList.valueOf(activeColor)
        tvProfile?.setTextColor(activeColor)
    }

    private fun refreshVitalsUI() {
        val vitalPrefs = getSharedPreferences("mHealth_Vitals", Context.MODE_PRIVATE)
        val profilePrefs = getSharedPreferences("mHealth_Profile", Context.MODE_PRIVATE)

        updateVitalUI(R.id.vital_age, profilePrefs.getString("age", "") ?: "")
        updateVitalUI(R.id.vital_height, vitalPrefs.getString("height", "") ?: "")
        updateVitalUI(R.id.vital_weight, vitalPrefs.getString("weight", "") ?: "")
    }

    private fun syncDataFromFirestore() {
        val user = auth.currentUser ?: return
        db.collection("users").document(user.uid).get()
            .addOnSuccessListener { document ->
                if (document.exists()) {
                    val name = document.getString("name") ?: "Your Name"
                    val age = document.getString("age") ?: ""
                    val height = document.getString("height") ?: ""
                    val weight = document.getString("weight") ?: ""

                    // Update UI
                    tvUserName.text = name
                    updateVitalUI(R.id.vital_age, age)
                    updateVitalUI(R.id.vital_height, height)
                    updateVitalUI(R.id.vital_weight, weight)

                    // Update Local Prefs (except image which is local only)
                    val prefs = getSharedPreferences("mHealth_Profile", Context.MODE_PRIVATE)
                    prefs.edit().apply {
                        putString("user_name", name)
                        putString("age", age)
                        apply()
                    }

                    val vitalPrefs = getSharedPreferences("mHealth_Vitals", Context.MODE_PRIVATE)
                    vitalPrefs.edit().apply {
                        putString("height", height)
                        putString("weight", weight)
                        apply()
                    }
                }
            }
    }

    private fun updateVitalUI(layoutId: Int, value: String) {
        val view = findViewById<View>(layoutId) ?: return
        val tvValue = view.findViewById<TextView>(R.id.tvVitalValue) ?: return
        
        if (value.isBlank() || value == "---") {
            tvValue.text = when (layoutId) {
                R.id.vital_age -> "_ _ _yrs"
                R.id.vital_height -> "_ _ _m"
                R.id.vital_weight -> "_ _ _kg"
                else -> "_ _ _"
            }
        } else {
            tvValue.text = value
        }
    }

    private fun updateUserUI() {
        val user = auth.currentUser
        val profilePrefs = getSharedPreferences("mHealth_Profile", Context.MODE_PRIVATE)

        if (user != null) {
            tvUserName.text = user.displayName ?: profilePrefs.getString("user_name", "Your Name")
            tvUserEmail.text = user.email
        } else {
            tvUserName.text = profilePrefs.getString("user_name", "Your Name")
            tvUserEmail.text = "Not logged in"
        }

        // Load the locally saved image URI
        val savedImageUriString = profilePrefs.getString("profile_image_uri", "")
        if (!savedImageUriString.isNullOrEmpty()) {
            val imageUri = Uri.parse(savedImageUriString)
            Glide.with(this)
                .load(imageUri)
                .placeholder(R.drawable.ic_user)
                .into(imgProfile)
            imgProfile.imageTintList = null
        } else {
            imgProfile.setImageResource(R.drawable.ic_user)
            imgProfile.imageTintList = ColorStateList.valueOf(Color.parseColor("#004D40"))
        }
    }

    private fun showEditNameDialog() {
        val prefs = getSharedPreferences("mHealth_Profile", Context.MODE_PRIVATE)
        val currentName = tvUserName.text.toString()

        val input = EditText(this)
        input.setText(if (currentName == "Your Name") "" else currentName)
        input.hint = "Enter your name"
        input.setPadding(50, 40, 50, 40)

        AlertDialog.Builder(this)
            .setTitle("Edit Name")
            .setView(input)
            .setPositiveButton("Save") { _, _ ->
                val newName = input.text.toString().trim()
                val finalName = if (newName.isNotEmpty()) newName else "Your Name"

                prefs.edit().putString("user_name", finalName).apply()
                tvUserName.text = finalName
                saveToFirestore("name", finalName)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun saveToFirestore(key: String, value: Any) {
        val user = auth.currentUser ?: return
        val data = mapOf(key to value)
        db.collection("users").document(user.uid).update(data)
            .addOnFailureListener {
                db.collection("users").document(user.uid).set(data, com.google.firebase.firestore.SetOptions.merge())
            }
    }

    private fun setupVitals() {
        findViewById<View>(R.id.vital_age).setOnClickListener { showEditVitalDialog("Age", "age", "yrs") }
        findViewById<View>(R.id.vital_height).setOnClickListener { showEditVitalDialog("Height", "height", "m") }
        findViewById<View>(R.id.vital_weight).setOnClickListener { showEditVitalDialog("Weight", "weight", "kg") }
        
        // Initial static setup
        setupVitalRow(R.id.vital_age, R.drawable.ic_age, "Age")
        setupVitalRow(R.id.vital_height, R.drawable.ic_height, "Height")
        setupVitalRow(R.id.vital_weight, R.drawable.ic_weight, "Weight")
        
        // Data loading is handled in onResume
    }

    private fun showEditVitalDialog(title: String, key: String, unit: String) {
        val vitalPrefs = getSharedPreferences("mHealth_Vitals", Context.MODE_PRIVATE)
        val profilePrefs = getSharedPreferences("mHealth_Profile", Context.MODE_PRIVATE)
        
        val currentValue = if (key == "age") {
            profilePrefs.getString(key, "") ?: ""
        } else {
            vitalPrefs.getString(key, "") ?: ""
        }

        val input = EditText(this)
        input.setText(currentValue.replace(unit, "").trim())
        input.hint = "Enter $title"
        input.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        input.setPadding(50, 40, 50, 40)

        AlertDialog.Builder(this)
            .setTitle("Edit $title")
            .setView(input)
            .setPositiveButton("Save") { _, _ ->
                val newValue = input.text.toString().trim()
                if (newValue.isNotEmpty()) {
                    val finalValue = "$newValue$unit"
                    if (key == "age") {
                        profilePrefs.edit().putString(key, finalValue).apply()
                        updateVitalUI(R.id.vital_age, finalValue)
                    } else {
                        vitalPrefs.edit().putString(key, finalValue).apply()
                        if (key == "height") updateVitalUI(R.id.vital_height, finalValue)
                        else updateVitalUI(R.id.vital_weight, finalValue)
                    }
                    saveToFirestore(key, finalValue)
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun setupVitalRow(layoutId: Int, iconId: Int, label: String) {
        val view = findViewById<View>(layoutId) ?: return
        view.findViewById<ImageView>(R.id.ivVitalIcon).setImageResource(iconId)
        view.findViewById<TextView>(R.id.tvVitalLabel).text = label
    }

    private fun setupGeneralOptions() {
        val rowEmergency = findViewById<View>(R.id.emergencyContact)
        rowEmergency.findViewById<TextView>(R.id.tvMenuText).text = "Emergency Contact"
        rowEmergency.findViewById<ImageView>(R.id.imgIcon).setImageResource(R.drawable.ic_phone)
        rowEmergency.setOnClickListener { showEmergencyNumberDialog() }

        val rowLoginLogout = findViewById<View>(R.id.loginLogout)
        val tvLogout = rowLoginLogout.findViewById<TextView>(R.id.tvMenuText)
        val imgLogout = rowLoginLogout.findViewById<ImageView>(R.id.imgIcon)

        val rowDeleteAccount = findViewById<View>(R.id.deleteAccount)
        rowDeleteAccount.findViewById<TextView>(R.id.tvMenuText).text = "Delete Account"
        val imgDelete = rowDeleteAccount.findViewById<ImageView>(R.id.imgIcon)
        imgDelete.setImageResource(R.drawable.ic_settings_outline)
        imgDelete.setColorFilter(Color.RED)
        rowDeleteAccount.findViewById<TextView>(R.id.tvMenuText).setTextColor(Color.RED)
        
        if (auth.currentUser != null) {
            tvLogout.text = "Logout"
            imgLogout.setImageResource(R.drawable.ic_user) // Using user icon for logout
            imgLogout.clearColorFilter()
            rowLoginLogout.setOnClickListener {
                auth.signOut()
                updateUserUI()
                refreshVitalsUI()
                Toast.makeText(this, "Logged out successfully", Toast.LENGTH_SHORT).show()
                // Update button text
                tvLogout.text = "Login"
                imgLogout.setImageResource(R.drawable.ic_user)
                rowLoginLogout.setOnClickListener {
                    // Reset the skipped flag so LoginActivity shows up
                    val authPrefs = getSharedPreferences("mHealth_Auth", Context.MODE_PRIVATE)
                    authPrefs.edit().putBoolean("login_skipped", false).commit()
                    
                    val intent = Intent(this, LoginActivity::class.java)
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    intent.putExtra("from_profile", true)
                    startActivity(intent)
                    finish()
                }
            }
            
            rowDeleteAccount.visibility = View.VISIBLE
            rowDeleteAccount.setOnClickListener { showDeleteAccountDialog() }
        } else {
            tvLogout.text = "Login"
            imgLogout.setImageResource(R.drawable.ic_user) // Using user icon for login
            imgLogout.clearColorFilter()
            rowLoginLogout.setOnClickListener {
                // Reset the skipped flag so LoginActivity shows up
                val authPrefs = getSharedPreferences("mHealth_Auth", Context.MODE_PRIVATE)
                authPrefs.edit().putBoolean("login_skipped", false).commit()

                val intent = Intent(this, LoginActivity::class.java)
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                intent.putExtra("from_profile", true)
                startActivity(intent)
                finish()
            }
            
            rowDeleteAccount.visibility = View.GONE
        }
    }

    private fun showDeleteAccountDialog() {
        AlertDialog.Builder(this)
            .setTitle("Delete Account")
            .setMessage("Are you sure you want to delete your account? This action cannot be undone.")
            .setPositiveButton("Delete") { _, _ ->
                val user = auth.currentUser
                user?.delete()?.addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        Toast.makeText(this, "Account deleted successfully", Toast.LENGTH_SHORT).show()
                        val intent = Intent(this, LoginActivity::class.java)
                        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                        startActivity(intent)
                        finish()
                    } else {
                        Toast.makeText(this, "Error deleting account: ${task.exception?.message}", Toast.LENGTH_LONG).show()
                    }
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun setupNavigation() {
        findViewById<View>(R.id.navHome).setOnClickListener {
            val intent = Intent(this, DashboardActivity::class.java)
            intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)
            startActivity(intent)
            finish()
        }
        
        findViewById<View>(R.id.navHistory).setOnClickListener {
            val intent = Intent(this, HistoryActivity::class.java)
            intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)
            startActivity(intent)
            finish()
        }

        findViewById<View>(R.id.navNotifications).setOnClickListener {
            val intent = Intent(this, NotificationsActivity::class.java)
            intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)
            startActivity(intent)
            finish()
        }
        
        findViewById<View>(R.id.navProfile).setOnClickListener {
            // Already on Profile
        }
        
        // Initial highlight
        highlightCurrentTab()
    }

    private fun showEmergencyNumberDialog() {
        val prefs = getSharedPreferences("mHealth_Emergency", Context.MODE_PRIVATE)
        val currentNumber = prefs.getString("emergency_number", "")

        val input = EditText(this)
        input.setText(currentNumber)
        input.hint = "Enter phone number"
        input.inputType = android.text.InputType.TYPE_CLASS_PHONE
        input.setPadding(50, 40, 50, 40)

        AlertDialog.Builder(this)
            .setTitle("Emergency Contact")
            .setMessage("This number will be used for quick calls during emergencies.")
            .setView(input)
            .setPositiveButton("Save") { _, _ ->
                val number = input.text.toString().trim()
                prefs.edit().putString("emergency_number", number).apply()
                Toast.makeText(this, "Emergency contact saved", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}
