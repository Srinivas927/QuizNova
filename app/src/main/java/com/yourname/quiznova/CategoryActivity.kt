package com.yourname.quiznova

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.yourname.quiznova.databinding.ActivityCategoryBinding

class CategoryActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCategoryBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCategoryBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.cardJava.setOnClickListener { startQuiz("Java") }
        binding.cardC.setOnClickListener { startQuiz("C") }
        binding.cardPhp.setOnClickListener { startQuiz("PHP") }
        binding.cardPython.setOnClickListener { startQuiz("Python") }
        
        binding.btnBack.setOnClickListener { finish() }
        binding.btnGoBack.setOnClickListener { finish() }
    }

    private fun startQuiz(topic: String) {
        val intent = Intent(this, QuizActivity::class.java)
        intent.putExtra("category", topic)
        startActivity(intent)
    }
}
