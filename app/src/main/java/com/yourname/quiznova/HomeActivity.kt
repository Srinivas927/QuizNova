package com.yourname.quiznova

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.yourname.quiznova.databinding.ActivityHomeBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.ktx.auth
import com.google.firebase.ktx.Firebase

class HomeActivity : AppCompatActivity() {

    private lateinit var binding: ActivityHomeBinding
    private lateinit var auth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityHomeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        auth = Firebase.auth
        
        // Redirect to Login if not authenticated
        if (auth.currentUser == null) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }
        
        setupClickListeners()
    }

    override fun onResume() {
        super.onResume()
        // Refresh stats and name every time the user returns to the Home page
        val currentUser = auth.currentUser
        if (currentUser != null) {
            loadUserStats(currentUser.uid)
            updateDisplayName(currentUser)
        }
    }

    private fun updateDisplayName(currentUser: com.google.firebase.auth.FirebaseUser) {
        val uid = currentUser.uid
        val prefs = getSharedPreferences("quiznova_prefs_$uid", MODE_PRIVATE)
        
        val fullName = prefs.getString("user_full_name", null)
        val displayName = fullName ?: currentUser.displayName
        
        val nameToShow = if (!displayName.isNullOrEmpty()) displayName
                         else currentUser.email?.substringBefore("@") ?: "User"
                         
        binding.tvWelcome.text = nameToShow
    }

    private fun loadUserStats(uid: String) {
        val prefs = getSharedPreferences("quiznova_prefs_$uid", MODE_PRIVATE)
        
        binding.tvPoints.text = prefs.getInt("total_points", 0).toString()
        binding.tvQuizzes.text = prefs.getInt("total_quizzes", 0).toString()
        
        val correct = prefs.getInt("total_correct", 0)
        val total = prefs.getInt("total_questions", 0)
        val accuracy = if (total > 0) (correct * 100 / total) else 0
        binding.tvAccuracy.text = "$accuracy%"
        
        binding.tvStreakCount.text = prefs.getInt("streak_count", 0).toString()

        // Show best time
        val bestTimeSeconds = prefs.getInt("best_time_seconds", 0)
        if (bestTimeSeconds > 0) {
            val mins = bestTimeSeconds / 60
            val secs = bestTimeSeconds % 60
            binding.tvBestTimeMin.text = "${mins}m"
            binding.tvBestTimeSec.text = " ${secs}s"
        } else {
            binding.tvBestTimeMin.text = "--"
            binding.tvBestTimeSec.text = ""
        }
    }

    private fun setupClickListeners() {
        // Logout button click
        binding.btnLogout.setOnClickListener {
            showLogoutDialog()
        }

        binding.ivProfile.setOnClickListener {
            // Optional: Profile click action
            Toast.makeText(this, "Profile feature coming soon!", Toast.LENGTH_SHORT).show()
        }

        binding.btnCoding.setOnClickListener {
            startActivity(Intent(this, CategoryActivity::class.java).putExtra("category", "Coding"))
        }
        binding.btnGK.setOnClickListener {
            startActivity(Intent(this, QuizActivity::class.java).putExtra("category", "General Knowledge"))
        }
        binding.btnAptitude.setOnClickListener {
            startActivity(Intent(this, QuizActivity::class.java).putExtra("category", "Aptitude"))
        }
    }

    private fun showLogoutDialog() {
        val dialog = android.app.AlertDialog.Builder(this)
            .setTitle("Logout?")
            .setMessage("Are you sure you want to logout?\nYou'll need to sign in again.")
            .setPositiveButton("Logout") { _, _ ->
                FirebaseAuth.getInstance().signOut()
                val intent = Intent(this, LoginActivity::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                startActivity(intent)
                finish()
            }
            .setNegativeButton("Cancel", null)
            .create()

        dialog.show()

        // Style the buttons
        dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE)
            ?.setTextColor(android.graphics.Color.parseColor("#EF4444"))
        dialog.getButton(android.app.AlertDialog.BUTTON_NEGATIVE)
            ?.setTextColor(android.graphics.Color.parseColor("#818CF8"))
    }
}
