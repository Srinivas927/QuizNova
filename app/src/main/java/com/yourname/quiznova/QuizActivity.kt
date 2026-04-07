package com.yourname.quiznova

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.os.CountDownTimer
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.yourname.quiznova.databinding.ActivityQuizBinding
import kotlinx.coroutines.launch
import kotlin.random.Random

class QuizActivity : AppCompatActivity(), View.OnClickListener {

    private lateinit var binding: ActivityQuizBinding
    private var mCurrentPosition: Int = 1
    private var mQuestionsList: MutableList<Question> = mutableListOf()
    private var mSelectedOptionPosition: Int = 0
    private var mCorrectAnswersCount: Int = 0
    private var mWrongAnswersCount: Int = 0
    private var mCategory: String? = null
    
    private var countDownTimer: CountDownTimer? = null
    private val mTimerDuration: Long = 30000 

    private var mCorrectFirstFive: Int = 0
    private var mWrongFirstFive: Int = 0
    private var mIsDifficultPath: Boolean = false
    private var mIsMediumPath: Boolean = false

    private val geminiAiHelper = GeminiAiHelper(Config.GEMINI_API_KEY)
    private var quizStartTime: Long = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityQuizBinding.inflate(layoutInflater)
        setContentView(binding.root)

        mCategory = intent.getStringExtra("category") ?: "Java"
        binding.tvCategory.text = mCategory
        
        quizStartTime = System.currentTimeMillis()

        generateInitialQuestions()

        binding.btnOptionOne.setOnClickListener(this)
        binding.btnOptionTwo.setOnClickListener(this)
        binding.btnOptionThree.setOnClickListener(this)
        binding.btnOptionFour.setOnClickListener(this)
        binding.btnSubmit.setOnClickListener(this)
        binding.btnBack.setOnClickListener { finish() }

        setupFleeingButton()
    }

    private fun isNetworkAvailable(): Boolean {
        val connectivityManager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = connectivityManager.activeNetwork ?: return false
        val activeNetwork = connectivityManager.getNetworkCapabilities(network) ?: return false
        return when {
            activeNetwork.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> true
            activeNetwork.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> true
            activeNetwork.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> true
            else -> false
        }
    }

    private fun setupFleeingButton() {
        binding.btnSubmit.setOnTouchListener { view, event ->
            if (event.action == MotionEvent.ACTION_DOWN || event.action == MotionEvent.ACTION_MOVE) {
                if (binding.btnSubmit.text == "SUBMIT ANSWER" && mSelectedOptionPosition == 0) {
                    fleeButton(view)
                    return@setOnTouchListener true
                }
            }
            false
        }
    }

    private fun fleeButton(view: View) {
        val parent = view.parent as View
        val maxX = parent.width - view.width
        val maxY = parent.height - view.height
        val randomX = Random.nextInt(0, maxX.coerceAtLeast(1)).toFloat()
        val minY = (parent.height * 0.7).toInt() 
        val randomY = Random.nextInt(minY, maxY.coerceAtLeast(minY + 1)).toFloat()

        view.animate().x(randomX).y(randomY).setDuration(150).start()
    }

    private fun resetSubmitButtonPosition() {
        binding.btnSubmit.animate().translationX(0f).translationY(0f).setDuration(300).start()
    }

    private fun startTimer() {
        countDownTimer?.cancel()
        countDownTimer = object : CountDownTimer(mTimerDuration, 1000) {
            override fun onTick(millisUntilFinished: Long) {
                val secondsRemaining = (millisUntilFinished / 1000).toInt()
                binding.tvTimer.text = secondsRemaining.toString()
                
                if (millisUntilFinished <= 5000) {
                    binding.tvTimer.setTextColor(Color.RED)
                } else {
                    binding.tvTimer.setTextColor(Color.parseColor("#F59E0B"))
                }
            }

            override fun onFinish() {
                binding.tvTimer.text = "0"
                handleTimeUp()
            }
        }.start()
    }

    private fun handleTimeUp() {
        if (mSelectedOptionPosition == 0) {
            Toast.makeText(this, "Time's up!", Toast.LENGTH_SHORT).show()
            resetSubmitButtonPosition()
            val question = mQuestionsList[mCurrentPosition - 1]
            answerView(question.correctAnswer, R.drawable.bg_option_correct)
            
            mWrongAnswersCount++
            binding.tvWrongCount.text = "● $mWrongAnswersCount wrong"

            if (mCurrentPosition <= 5) mWrongFirstFive++
            
            mSelectedOptionPosition = -1
            binding.btnSubmit.text = if (mCurrentPosition == mQuestionsList.size) "FINISH" else "NEXT QUESTION"
        }
    }

    private fun showAiNotification(message: String) {
        binding.tvAiNotificationText.text = message
        binding.cvAiNotification.animate()
            .translationY(160f)
            .setDuration(600)
            .withEndAction {
                binding.cvAiNotification.postDelayed({
                    binding.cvAiNotification.animate()
                        .translationY(0f)
                        .setDuration(600)
                        .start()
                }, 3000)
            }
            .start()
    }

    private fun generateInitialQuestions() {
        binding.loadingLayout.visibility = View.VISIBLE
        binding.quizContent.visibility = View.GONE

        if (!isNetworkAvailable()) {
            showAiNotification("Offline: Loading default questions.")
            loadDefaultInitialQuestions()
            startQuiz()
            return
        }

        lifecycleScope.launch {
            val questions = geminiAiHelper.generateQuestions(mCategory!!, 5)
            if (questions.isNotEmpty()) {
                mQuestionsList.clear()
                mQuestionsList.addAll(questions.shuffled()) // Shuffle initial questions
                startQuiz()
            } else {
                showAiNotification("AI failed. Loading defaults.")
                loadDefaultInitialQuestions()
                startQuiz()
            }
        }
    }

    private fun startQuiz() {
        binding.loadingLayout.visibility = View.GONE
        binding.quizContent.visibility = View.VISIBLE
        binding.progressBar.max = 12
        setQuestion()
    }

    private fun setQuestion() {
        if (mCurrentPosition > mQuestionsList.size) return
        
        val question = mQuestionsList[mCurrentPosition - 1]
        defaultOptionsView()
        resetSubmitButtonPosition()

        binding.btnSubmit.text = if (mCurrentPosition == mQuestionsList.size) "FINISH" else "SUBMIT ANSWER"

        binding.progressBar.progress = mCurrentPosition
        binding.tvProgressCount.text = "$mCurrentPosition / ${mQuestionsList.size}"
        binding.tvQuestionNumber.text = "QUESTION ${String.format("%02d", mCurrentPosition)}"
        
        // Shuffle options for the question
        val options = mutableListOf(
            Pair(question.optionOne, 1),
            Pair(question.optionTwo, 2),
            Pair(question.optionThree, 3),
            Pair(question.optionFour, 4)
        ).shuffled()

        binding.tvQuestion.text = question.question
        
        binding.btnOptionOne.text = "A.  ${options[0].first}"
        binding.btnOptionOne.tag = options[0].second
        
        binding.btnOptionTwo.text = "B.  ${options[1].first}"
        binding.btnOptionTwo.tag = options[1].second
        
        binding.btnOptionThree.text = "C.  ${options[2].first}"
        binding.btnOptionThree.tag = options[2].second
        
        binding.btnOptionFour.text = "D.  ${options[3].first}"
        binding.btnOptionFour.tag = options[3].second
        
        startTimer()
    }

    private fun defaultOptionsView() {
        val options = arrayListOf(binding.btnOptionOne, binding.btnOptionTwo, binding.btnOptionThree, binding.btnOptionFour)
        for (option in options) {
            option.setTextColor(Color.parseColor("#BFBFFF"))
            option.setBackgroundResource(R.drawable.bg_option_default)
            option.isEnabled = true
        }
    }

    override fun onClick(v: View?) {
        if (binding.btnSubmit.text == "NEXT QUESTION" || binding.btnSubmit.text == "FINISH" && mSelectedOptionPosition != 0) {
             if (v?.id != binding.btnSubmit.id) return
        }

        when (v?.id) {
            binding.btnOptionOne.id -> selectedOptionView(binding.btnOptionOne, binding.btnOptionOne.tag as Int)
            binding.btnOptionTwo.id -> selectedOptionView(binding.btnOptionTwo, binding.btnOptionTwo.tag as Int)
            binding.btnOptionThree.id -> selectedOptionView(binding.btnOptionThree, binding.btnOptionThree.tag as Int)
            binding.btnOptionFour.id -> selectedOptionView(binding.btnOptionFour, binding.btnOptionFour.tag as Int)
            binding.btnSubmit.id -> handleSubmit()
        }
    }

    private fun handleSubmit() {
        if (mSelectedOptionPosition <= 0) {
            if (mSelectedOptionPosition == 0 && binding.btnSubmit.text == "SUBMIT ANSWER") return

            mCurrentPosition++
            
            if (mCurrentPosition == 6 && !mIsDifficultPath && !mIsMediumPath) {
                countDownTimer?.cancel()
                adaptQuestions()
            } else if (mCurrentPosition <= mQuestionsList.size) {
                setQuestion()
            } else {
                countDownTimer?.cancel()
                val timeTakenSeconds = ((System.currentTimeMillis() - quizStartTime) / 1000).toInt()
                val intent = Intent(this, ResultActivity::class.java)
                intent.putExtra("score", mCorrectAnswersCount)
                intent.putExtra("total", mQuestionsList.size)
                intent.putExtra("category", mCategory)
                intent.putExtra("time_taken", timeTakenSeconds)
                startActivity(intent)
                finish()
            }
        } else {
            countDownTimer?.cancel()
            resetSubmitButtonPosition()
            val question = mQuestionsList[mCurrentPosition - 1]
            
            binding.btnOptionOne.isEnabled = false
            binding.btnOptionTwo.isEnabled = false
            binding.btnOptionThree.isEnabled = false
            binding.btnOptionFour.isEnabled = false

            if (question.correctAnswer != mSelectedOptionPosition) {
                highlightAnswer(mSelectedOptionPosition, R.drawable.bg_option_wrong)
                highlightAnswer(question.correctAnswer, R.drawable.bg_option_correct)
                mWrongAnswersCount++
                binding.tvWrongCount.text = "● $mWrongAnswersCount wrong"
                if (mCurrentPosition <= 5) mWrongFirstFive++
            } else {
                mCorrectAnswersCount++
                binding.tvCorrectCount.text = "● $mCorrectAnswersCount correct"
                if (mCurrentPosition <= 5) mCorrectFirstFive++
                highlightAnswer(question.correctAnswer, R.drawable.bg_option_correct)
            }

            binding.btnSubmit.text = if (mCurrentPosition == mQuestionsList.size) "FINISH" else "NEXT QUESTION"
            mSelectedOptionPosition = 0
        }
    }

    private fun highlightAnswer(answerValue: Int, drawable: Int) {
        val options = arrayListOf(binding.btnOptionOne, binding.btnOptionTwo, binding.btnOptionThree, binding.btnOptionFour)
        for (option in options) {
            if (option.tag as Int == answerValue) {
                option.setBackgroundResource(drawable)
                option.setTextColor(Color.WHITE)
            }
        }
    }

    private fun adaptQuestions() {
        binding.loadingLayout.visibility = View.VISIBLE
        binding.quizContent.visibility = View.GONE
        
        val level = if (mCorrectFirstFive >= 4) "Difficult" else "Medium"

        if (!isNetworkAvailable()) {
            showAiNotification("Offline: Loading default $level questions.")
            mQuestionsList.addAll(getDefaultAdaptedQuestions(level).shuffled()) // Shuffle adapted fallback
            completeAdaptation()
            return
        }
        
        lifecycleScope.launch {
            val extraQuestions = geminiAiHelper.generateQuestions("$level questions about $mCategory", 7)
            if (extraQuestions.isNotEmpty()) {
                mQuestionsList.addAll(extraQuestions.shuffled()) // Shuffle adapted AI questions
                mIsDifficultPath = (level == "Difficult")
                mIsMediumPath = (level == "Medium")
                showAiNotification("AI: Loading $level questions.")
            } else {
                showAiNotification("AI failed. Loading defaults.")
                mQuestionsList.addAll(getDefaultAdaptedQuestions(level).shuffled())
            }
            completeAdaptation()
        }
    }

    private fun completeAdaptation() {
        binding.progressBar.max = mQuestionsList.size
        binding.loadingLayout.visibility = View.GONE
        binding.quizContent.visibility = View.VISIBLE
        setQuestion()
    }

    private fun answerView(answer: Int, drawble: Int) {
        // Fallback for time-up situation
        highlightAnswer(answer, drawble)
    }

    private fun selectedOptionView(btn: Button, selectedOptionNum: Int) {
        defaultOptionsView()
        resetSubmitButtonPosition() 
        mSelectedOptionPosition = selectedOptionNum
        btn.setTextColor(Color.WHITE)
        btn.setBackgroundResource(R.drawable.bg_option_selected)
    }

    override fun onDestroy() {
        super.onDestroy()
        countDownTimer?.cancel()
    }

    private fun loadDefaultInitialQuestions() {
        mQuestionsList.addAll(getFallbackQuestions(mCategory ?: "General Knowledge", 1, 5).shuffled())
    }

    private fun getDefaultAdaptedQuestions(level: String): List<Question> {
        return getFallbackQuestions(mCategory ?: "General Knowledge", 6, 12)
    }

    private fun getFallbackQuestions(category: String, start: Int, end: Int): List<Question> {
        val list = mutableListOf<Question>()
        for (i in start..end) {
            when (category) {
                "Java" -> {
                    when(i) {
                        1 -> list.add(Question(1, "Which of these is not a Java feature?", "Dynamic", "Architecture Neutral", "Use of pointers", "Object-oriented", 3, 1))
                        2 -> list.add(Question(2, "What is the return type of a constructor?", "int", "void", "None of the mentioned", "Object", 3, 1))
                        3 -> list.add(Question(3, "Which package contains the Random class?", "java.util", "java.lang", "java.io", "java.net", 1, 1))
                        4 -> list.add(Question(4, "An expression involving byte, int, and literal numbers is promoted to which of these?", "int", "long", "byte", "float", 1, 1))
                        5 -> list.add(Question(5, "Which keyword is used for accessing the features of a package?", "package", "import", "extends", "export", 2, 1))
                        6 -> list.add(Question(6, "Which of these is a non-access modifier?", "public", "private", "protected", "static", 4, 2))
                        7 -> list.add(Question(7, "Which method can be used to find the length of a string?", "size()", "length()", "index()", "len()", 2, 2))
                        8 -> list.add(Question(8, "Which class is the superclass of all classes in Java?", "Class", "Object", "Root", "Parent", 2, 2))
                        9 -> list.add(Question(9, "Which of these selection statements test only for equality?", "if", "switch", "if & switch", "none", 2, 2))
                        10 -> list.add(Question(10, "Which keyword is used to prevent any method from being overridden?", "package", "import", "final", "export", 3, 2))
                        11 -> list.add(Question(11, "Which keyword is used to refer to current class object?", "super", "this", "new", "current", 2, 2))
                        12 -> list.add(Question(12, "Which exception is thrown when an array index is out of bounds?", "ArrayException", "ArrayIndexOutOfBoundsException", "IndexException", "OverflowException", 2, 2))
                    }
                }
                "Python" -> {
                    when(i) {
                        1 -> list.add(Question(1, "Who developed Python?", "Guido van Rossum", "Dennis Ritchie", "James Gosling", "Bjarne Stroustrup", 1, 1))
                        2 -> list.add(Question(2, "Which type of Programming does Python support?", "object-oriented", "structured", "functional", "all of the above", 4, 1))
                        3 -> list.add(Question(3, "Is Python case sensitive when dealing with identifiers?", "no", "yes", "machine dependent", "none", 2, 1))
                        4 -> list.add(Question(4, "Which of the following is the correct extension of the Python file?", ".python", ".pl", ".py", ".p", 3, 1))
                        5 -> list.add(Question(5, "Is Python code compiled or interpreted?", "Compiled", "Interpreted", "Both", "None", 3, 1))
                        6 -> list.add(Question(6, "Which keyword is used for function declaration in Python?", "function", "def", "fun", "define", 2, 2))
                        7 -> list.add(Question(7, "Which of these is a mutable data type in Python?", "tuple", "list", "string", "int", 2, 2))
                        8 -> list.add(Question(8, "What is the output of 2**3 in Python?", "6", "8", "9", "5", 2, 2))
                        9 -> list.add(Question(9, "Which method is used to remove whitespaces from start and end of a string?", "strip()", "trim()", "clear()", "remove()", 1, 2))
                        10 -> list.add(Question(10, "Which collection is ordered, changeable, and allows duplicate members?", "Set", "Dictionary", "List", "Tuple", 3, 2))
                        11 -> list.add(Question(11, "Which of these is NOT a logical operator in Python?", "and", "or", "not", "xor", 4, 2))
                        12 -> list.add(Question(12, "How do you start a while loop in Python?", "while (x > 5)", "while x > 5:", "while x > 5 then:", "if x > 5 then while:", 2, 2))
                    }
                }
                "C" -> {
                    when(i) {
                        1 -> list.add(Question(1, "Who is the father of C language?", "Steve Jobs", "James Gosling", "Dennis Ritchie", "Rasmus Lerdorf", 3, 1))
                        2 -> list.add(Question(2, "Which of the following is not a valid C variable name?", "int number;", "float rate;", "int variable_count;", "int main_var;", 4, 1))
                        3 -> list.add(Question(3, "All keywords in C are in ____________", "LowerCase letters", "UpperCase letters", "CamelCase letters", "None of the mentioned", 1, 1))
                        4 -> list.add(Question(4, "Which of the following is true for variable names in C?", "They can contain alphanumeric characters", "It is not an error to declare a variable to be one of the keywords", "Variable names cannot start with a digit", "Variable can be of any length", 3, 1))
                        5 -> list.add(Question(5, "Which is valid C expression?", "int my_num = 100;", "int my_num = 100000;", "int my num = 1000;", "int my_num_var = 10000;", 2, 1))
                        6 -> list.add(Question(6, "Which header file is used for standard input/output?", "conio.h", "stdio.h", "string.h", "math.h", 2, 2))
                        7 -> list.add(Question(7, "What is the size of 'int' data type in C on a 32-bit system?", "2 bytes", "4 bytes", "1 byte", "8 bytes", 2, 2))
                        8 -> list.add(Question(8, "Which operator is used to get the address of a variable?", "*", "&", "->", "@", 2, 2))
                        9 -> list.add(Question(9, "What is the result of 5 / 2 in integer division in C?", "2.5", "2", "3", "0", 2, 2))
                        10 -> list.add(Question(10, "Which keyword is used to exit from a loop?", "continue", "exit", "break", "return", 3, 2))
                        11 -> list.add(Question(11, "A pointer is ____________", "a keyword used to create variables", "a variable that stores address of another variable", "a data type in C", "none of the mentioned", 2, 2))
                        12 -> list.add(Question(12, "What is the return type of 'printf' function?", "int", "void", "char*", "float", 1, 2))
                    }
                }
                "PHP" -> {
                    when(i) {
                        1 -> list.add(Question(1, "What does PHP stand for?", "Hypertext Preprocessor", "Pretext Hypertext Preprocessor", "Personal Home Processor", "None", 1, 1))
                        2 -> list.add(Question(2, "PHP server scripts are surrounded by which delimiters?", "<?php...?>", "<&>...</&>", "<script>...</script>", "<p>...</p>", 1, 1))
                        3 -> list.add(Question(3, "How do you write 'Hello World' in PHP?", "Document.Write('Hello World');", "echo 'Hello World';", "print('Hello World');", "Both echo and print", 4, 1))
                        4 -> list.add(Question(4, "All variables in PHP start with which symbol?", "!", "&", "$", "@", 3, 1))
                        5 -> list.add(Question(5, "What is the correct way to end a PHP statement?", ".", "new line", ";", "!", 3, 1))
                        6 -> list.add(Question(6, "Which function is used to get the length of a string in PHP?", "len()", "strlen()", "length()", "size()", 2, 2))
                        7 -> list.add(Question(7, "How do you create an array in PHP?", "\$arr = array(1,2);", "\$arr = [1,2];", "Both of above", "none", 3, 2))
                        8 -> list.add(Question(8, "Which superglobal variable holds information about headers, paths, and script locations?", "\$_GLOBALS", "\$_SERVER", "\$_GET", "\$_SESSION", 2, 2))
                        9 -> list.add(Question(9, "What is the default file extension for PHP files?", ".html", ".php", ".ph", ".xml", 2, 2))
                        10 -> list.add(Question(10, "Which operator is used to concatenate two strings in PHP?", "+", "concat", ".", "&", 3, 2))
                        11 -> list.add(Question(11, "Which function is used to start a session in PHP?", "session_start()", "start_session()", "begin_session()", "session_begin()", 1, 2))
                        12 -> list.add(Question(12, "How do you define a constant in PHP?", "const MY_CONST = 1;", "define(\"MY_CONST\", 1);", "Both of above", "none", 3, 2))
                    }
                }
                "General Knowledge" -> {
                    when(i) {
                        1 -> list.add(Question(1, "Which is the largest country in the world?", "India", "Russia", "China", "USA", 2, 1))
                        2 -> list.add(Question(2, "Which is the smallest country in the world?", "Vatican City", "Monaco", "Maldives", "San Marino", 1, 1))
                        3 -> list.add(Question(3, "Which is the longest river in the world?", "Amazon", "Nile", "Ganga", "Mississippi", 2, 1))
                        4 -> list.add(Question(4, "Which is the largest desert in the world?", "Sahara", "Gobi", "Thar", "Antarctica", 4, 1))
                        5 -> list.add(Question(5, "Which is the highest mountain peak in the world?", "K2", "Kangchenjunga", "Mount Everest", "Lhotse", 3, 1))
                        6 -> list.add(Question(6, "Who was the first person to step on the Moon?", "Buzz Aldrin", "Neil Armstrong", "Yuri Gagarin", "Elon Musk", 2, 2))
                        7 -> list.add(Question(7, "Which planet is known as the Red Planet?", "Venus", "Mars", "Jupiter", "Saturn", 2, 2))
                        8 -> list.add(Question(8, "What is the capital of Japan?", "Seoul", "Beijing", "Tokyo", "Bangkok", 3, 2))
                        9 -> list.add(Question(9, "Which element has the chemical symbol 'O'?", "Gold", "Oxygen", "Osmium", "Iron", 2, 2))
                        10 -> list.add(Question(10, "Who painted the Mona Lisa?", "Van Gogh", "Picasso", "Leonardo da Vinci", "Dalí", 3, 2))
                        11 -> list.add(Question(11, "Which country is also known as the Land of the Rising Sun?", "China", "Japan", "Thailand", "Norway", 2, 2))
                        12 -> list.add(Question(12, "Which is the largest organ in the human body?", "Heart", "Liver", "Skin", "Lungs", 3, 2))
                    }
                }
                "Aptitude" -> {
                    when(i) {
                        1 -> list.add(Question(1, "A person crosses a 600 m long street in 5 minutes. What is his speed in km/hr?", "3.6", "7.2", "8.4", "10", 2, 1))
                        2 -> list.add(Question(2, "If 20% of a = b, then b% of 20 is the same as:", "4% of a", "5% of a", "20% of a", "None", 1, 1))
                        3 -> list.add(Question(3, "The sum of two numbers is 25 and their difference is 13. Find their product.", "114", "124", "104", "134", 1, 1))
                        4 -> list.add(Question(4, "Find the average of first 40 natural numbers.", "20", "20.5", "21", "21.5", 2, 1))
                        5 -> list.add(Question(5, "Which one of the following is a prime number?", "115", "119", "127", "133", 3, 1))
                        6 -> list.add(Question(6, "What is the next number in the sequence: 2, 4, 8, 16, ...?", "24", "30", "32", "64", 3, 2))
                        7 -> list.add(Question(7, "Find the value of (1000 + 100 + 10 + 1).", "1111", "1001", "1101", "1011", 1, 2))
                        8 -> list.add(Question(8, "A train 120m long passes a pole in 9 seconds. What is its speed?", "40 km/h", "48 km/h", "56 km/h", "60 km/h", 2, 2))
                        9 -> list.add(Question(9, "Which of these is the largest 4-digit number divisible by 7?", "9999", "9996", "9989", "9975", 2, 2))
                        10 -> list.add(Question(10, "What is 15% of 200?", "25", "30", "35", "40", 2, 2))
                        11 -> list.add(Question(11, "Simplify: (4 * 5) + (10 / 2) - 3", "20", "22", "25", "18", 2, 2))
                        12 -> list.add(Question(12, "If a car travels 120km in 2 hours, what is its speed?", "50 km/h", "60 km/h", "70 km/h", "80 km/h", 2, 2))
                    }
                }
                else -> {
                    list.add(Question(i, "Default Question $i for $category", "Option 1", "Option 2", "Option 3", "Option 4", 1, 1))
                }
            }
        }
        return list
    }
}
