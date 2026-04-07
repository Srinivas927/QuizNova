package com.yourname.quiznova

import android.util.Log
import com.google.ai.client.generativeai.GenerativeModel
import com.google.ai.client.generativeai.type.content
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.Random

class GeminiAiHelper(apiKey: String) {
    private val generativeModel = GenerativeModel(
        modelName = "gemini-1.5-flash",
        apiKey = apiKey
    )

    suspend fun generateQuestions(topic: String, count: Int = 5): List<Question> = withContext(Dispatchers.IO) {
        val seed = Random().nextInt(1000)
        val prompt = """
            Generate $count unique and diverse multiple choice questions about $topic.
            Use a variety of sub-topics within $topic.
            Randomness seed: $seed. Ensure the questions are different from common ones.
            Return the result ONLY as a JSON array of objects with the following format:
            [
              {
                "id": 1,
                "question": "Question text",
                "optionOne": "Option 1",
                "optionTwo": "Option 2",
                "optionThree": "Option 3",
                "optionFour": "Option 4",
                "correctAnswer": 1,
                "difficulty": 1
              }
            ]
            The correctAnswer should be an integer from 1 to 4.
            Difficulty should be 1.
        """.trimIndent()

        try {
            val response = generativeModel.generateContent(prompt)
            val jsonString = response.text?.replace("```json", "")?.replace("```", "")?.trim() ?: ""
            
            if (jsonString.isEmpty()) {
                Log.e("GeminiAiHelper", "Empty response from Gemini")
                return@withContext emptyList()
            }

            val jsonArray = JSONArray(jsonString)
            val questions = mutableListOf<Question>()

            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                questions.add(
                    Question(
                        id = obj.getInt("id"),
                        question = obj.getString("question"),
                        optionOne = obj.getString("optionOne"),
                        optionTwo = obj.getString("optionTwo"),
                        optionThree = obj.getString("optionThree"),
                        optionFour = obj.getString("optionFour"),
                        correctAnswer = obj.getInt("correctAnswer"),
                        difficulty = obj.getInt("difficulty")
                    )
                )
            }
            return@withContext questions
        } catch (e: Exception) {
            Log.e("GeminiAiHelper", "Error generating questions: ${e.message}", e)
            return@withContext emptyList()
        }
    }

    suspend fun generateSimpleText(prompt: String): String = withContext(Dispatchers.IO) {
        try {
            val response = generativeModel.generateContent(prompt)
            return@withContext response.text ?: "Great job completing the quiz!"
        } catch (e: Exception) {
            Log.e("GeminiAiHelper", "Error generating text: ${e.message}", e)
            return@withContext "Great job! Keep practicing to master the topic."
        }
    }
}
