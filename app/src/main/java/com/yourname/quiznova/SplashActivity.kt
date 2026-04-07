package com.yourname.quiznova

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.animation.AnimationUtils
import android.view.animation.OvershootInterpolator
import androidx.appcompat.app.AppCompatActivity
import com.yourname.quiznova.databinding.ActivitySplashBinding

class SplashActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySplashBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(binding.root)

        supportActionBar?.hide()

        // 1. Start background glowing pulse animation
        val glowAnim = AnimationUtils.loadAnimation(this, R.anim.glow_anim)
        binding.logoGlow.startAnimation(glowAnim)

        // 2. Start star twinkling animations
        val starAnim = AnimationUtils.loadAnimation(this, R.anim.star_twinkle)
        binding.star1.startAnimation(starAnim)
        binding.star2.startAnimation(starAnim)
        binding.star3.startAnimation(starAnim)
        binding.star4.startAnimation(starAnim)

        // 3. Animate Logo: Scale up and Fade in with Overshoot effect
        binding.ivLogo.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(1200)
            .setInterpolator(OvershootInterpolator())
            .start()

        // 4. Animate Title (QuizNova): Slide up and Fade in
        binding.llTitle.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(1000)
            .setStartDelay(600)
            .start()

        // 5. Animate Tagline: Simple Fade in
        binding.tvTagline.animate()
            .alpha(1f)
            .setDuration(800)
            .setStartDelay(1200)
            .start()
            
        // 6. Animate Progress Bar: Fade in
        binding.progressBar.animate()
            .alpha(1f)
            .setDuration(500)
            .setStartDelay(1500)
            .start()

        // Navigate always to LoginActivity after 3 seconds
        Handler(Looper.getMainLooper()).postDelayed({
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }, 3000)
    }
}
