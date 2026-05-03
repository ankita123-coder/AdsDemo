package com.example.mykotlintutorial

import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.mykotlintutorial.databinding.ActivityFirstActiivtyBinding

class FirstActiivty : AppCompatActivity() {
    lateinit var binding: ActivityFirstActiivtyBinding
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding= ActivityFirstActiivtyBinding.inflate(layoutInflater)
        setContentView(binding.main)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        binding.b1.setOnClickListener {
            InterstitialAdManager.showAdThenOpen(
                this@FirstActiivty,
                Intent(this@FirstActiivty, SecondActivity::class.java)
            )
        }
        binding.b2.setOnClickListener {
            InterstitialAdManager.showAdThenOpen(
                this@FirstActiivty,
                Intent(this@FirstActiivty, MainActivity::class.java)
            )
        }
        binding.b3.setOnClickListener {
            InterstitialAdManager.showAdThenOpen(
                this@FirstActiivty,
                Intent(this@FirstActiivty, FirstActiivty::class.java)
            )

        }
    }
}
