package com.yourname.quiznova

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.yourname.quiznova.databinding.ActivityResultBinding
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

class ResultActivity : AppCompatActivity() {

    private lateinit var binding: ActivityResultBinding
    private val geminiAiHelper = GeminiAiHelper(Config.GEMINI_API_KEY)
    private var mSelectedRating: Int = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityResultBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val score = intent.getIntExtra("score", 0)
        val total = intent.getIntExtra("total", 0)
        val category = intent.getStringExtra("category") ?: "Quiz"
        val timeTakenSeconds = intent.getIntExtra("time_taken", 0)
        val correctAnswers = intent.getIntExtra("correct", score)
        val wrongAnswers = intent.getIntExtra("wrong", total - score)

        binding.tvScoreCorrect.text = correctAnswers.toString()
        binding.tvScoreTotal.text = total.toString()
        binding.tvCorrect.text = correctAnswers.toString()
        binding.tvWrong.text = wrongAnswers.toString()
        
        val mins = timeTakenSeconds / 60
        val secs = timeTakenSeconds % 60
        binding.tvTime.text = if (mins > 0) "${mins}m ${secs}s" else "${secs}s"

        // Update Stats in SharedPreferences
        updateUserStats(score, total, timeTakenSeconds)

        generateAiFeedback(score, total, category)

        setupFeedbackSection()

        binding.btnPlayAgain.setOnClickListener {
            val intent = Intent(this, QuizActivity::class.java)
            intent.putExtra("category", category)
            startActivity(intent)
            finish()
        }

        binding.btnHome.setOnClickListener {
            navigateToHome()
        }
    }

    private fun navigateToHome() {
        val intent = Intent(this, HomeActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        startActivity(intent)
        finish()
    }

    override fun onBackPressed() {
        super.onBackPressed()
        navigateToHome()
    }

    private fun updateUserStats(score: Int, total: Int, timeTaken: Int) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val prefs = getSharedPreferences("quiznova_prefs_$uid", Context.MODE_PRIVATE)
        val editor = prefs.edit()

        // 1. Update Points
        val currentPoints = prefs.getInt("total_points", 0)
        editor.putInt("total_points", currentPoints + (score * 10))

        // 2. Update Quizzes Count
        val currentQuizzes = prefs.getInt("total_quizzes", 0)
        editor.putInt("total_quizzes", currentQuizzes + 1)

        // 3. Update Accuracy Calculation
        val totalCorrect = prefs.getInt("total_correct", 0) + score
        val totalQuestions = prefs.getInt("total_questions", 0) + total
        editor.putInt("total_correct", totalCorrect)
        editor.putInt("total_questions", totalQuestions)

        // 4. Update Streak
        val currentStreak = prefs.getInt("streak_count", 0)
        editor.putInt("streak_count", currentStreak + 1)

        // 5. Update Best Time
        val prevBest = prefs.getInt("best_time_seconds", 0)
        if (timeTaken > 0) {
            if (prevBest == 0 || timeTaken < prevBest) {
                editor.putInt("best_time_seconds", timeTaken)
                binding.tvBestTime.text = "NEW BEST!"
                binding.tvBestTime.visibility = View.VISIBLE
            } else {
                val bMins = prevBest / 60
                val bSecs = prevBest % 60
                binding.tvBestTime.text = "Best: ${if (bMins > 0) "${bMins}m ${bSecs}s" else "${bSecs}s"}"
                binding.tvBestTime.visibility = View.VISIBLE
            }
        }

        editor.apply()
    }

    private fun setupFeedbackSection() {
        val stars = arrayOf(binding.star1, binding.star2, binding.star3, binding.star4, binding.star5)
        
        for (i in stars.indices) {
            stars[i].setOnClickListener {
                updateStarRating(i + 1)
            }
        }

        binding.btnSubmitFeedback.setOnClickListener {
            val feedbackText = binding.etSuggestion.text.toString()

            if (mSelectedRating == 0) {
                Toast.makeText(this, "Please provide a rating", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            Toast.makeText(this, "Thank you for your feedback!", Toast.LENGTH_LONG).show()
            
            binding.btnSubmitFeedback.isEnabled = false
            binding.btnSubmitFeedback.text = "Feedback Sent"
            binding.etSuggestion.isEnabled = false
            for (star in stars) star.isEnabled = false
        }
    }

    private fun updateStarRating(rating: Int) {
        mSelectedRating = rating
        val stars = arrayOf(binding.star1, binding.star2, binding.star3, binding.star4, binding.star5)
        for (i in stars.indices) {
            if (i < rating) {
                stars[i].setImageResource(R.drawable.ic_star_filled)
            } else {
                stars[i].setImageResource(R.drawable.ic_star_outline)
            }
        }
    }

    private fun generateAiFeedback(score: Int, total: Int, category: String) {
        val prompt = "The user scored $score out of $total in a $category quiz. " +
                "Give a short, encouraging feedback and suggest 2 specific areas to improve in $category."

        lifecycleScope.launch {
            try {
                val feedback = geminiAiHelper.generateSimpleText(prompt)
                binding.tvAiFeedback.text = feedback
            } catch (e: Exception) {
                binding.tvAiFeedback.text = "Great job! Keep practicing to master $category."
            }
        }
    }
}
