package com.yourname.quiznova

data class Question(
    val id: Int,
    val question: String,
    val optionOne: String,
    val optionTwo: String,
    val optionThree: String,
    val optionFour: String,
    val correctAnswer: Int,
    val difficulty: Int // 1: Easy, 2: Medium, 3: Hard
)
