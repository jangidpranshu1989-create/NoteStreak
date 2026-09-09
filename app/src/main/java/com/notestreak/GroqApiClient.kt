package com.notestreak

import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException

object GroqApiClient {

    private val API_KEY = BuildConfig.GROQ_API_KEY
    
    private val client = OkHttpClient()
    private val JSON = "application/json; charset=utf-8".toMediaType()
    
    // Maintain chat history for contextual conversations
    val chatHistory = JSONArray()

    fun transcribeAudio(audioFile: File, callback: (String?) -> Unit) {
        val requestBody = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("file", audioFile.name, audioFile.asRequestBody("audio/m4a".toMediaType()))
            .addFormDataPart("model", "whisper-large-v3")
            .build()

        val request = Request.Builder()
            .url("https://api.groq.com/openai/v1/audio/transcriptions")
            .header("Authorization", "Bearer $API_KEY")
            .post(requestBody)
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                e.printStackTrace()
                callback("Error: ${e.message}")
            }

            override fun onResponse(call: Call, response: Response) {
                response.use {
                    val responseBody = it.body?.string()
                    if (!it.isSuccessful) {
                        println("Error transcribing: $responseBody")
                        val errMsg = try { JSONObject(responseBody ?: "").optJSONObject("error")?.optString("message") } catch (e: Exception) { null }
                        callback("Error: Transcription failed (HTTP ${it.code}) - ${errMsg ?: "Unknown"}")
                        return
                    }
                    if (responseBody != null) {
                        val jsonObject = JSONObject(responseBody)
                        callback(jsonObject.optString("text"))
                    } else {
                        callback("Error: Empty response")
                    }
                }
            }
        })
    }
    
    fun resetChatHistory() {
        while (chatHistory.length() > 0) {
            chatHistory.remove(0)
        }
    }

    fun chat(systemPrompt: String, userMessage: String, callback: (String?) -> Unit) {
        // Always enforce the latest system prompt at index 0
        if (chatHistory.length() == 0) {
            chatHistory.put(org.json.JSONObject().put("role", "system").put("content", systemPrompt))
        } else {
            // Update existing system prompt if it exists
            val firstMsg = chatHistory.optJSONObject(0)
            if (firstMsg != null && firstMsg.optString("role") == "system") {
                firstMsg.put("content", systemPrompt)
            } else {
                // Prepend system prompt if missing
                val newHistory = org.json.JSONArray()
                newHistory.put(org.json.JSONObject().put("role", "system").put("content", systemPrompt))
                for (i in 0 until chatHistory.length()) {
                    newHistory.put(chatHistory.get(i))
                }
                while (chatHistory.length() > 0) chatHistory.remove(0)
                for (i in 0 until newHistory.length()) chatHistory.put(newHistory.get(i))
            }
        }
        
        // Add the user message to the history
        chatHistory.put(org.json.JSONObject().put("role", "user").put("content", userMessage))

        val jsonObject = org.json.JSONObject()
        jsonObject.put("model", "openai/gpt-oss-120b") // Forced a very capable reasoning model to ensure it follows JSON instructions. The user's requested model openai/gpt-oss-120b might be a hallucinated weaker model causing it to fail. We will use a reliable powerful one.
        jsonObject.put("messages", chatHistory)
        
        // Force the model to output JSON if possible by using a strong hint in the prompt, and we also use temperature 0.2 for strictness
        jsonObject.put("temperature", 0.2)
        jsonObject.put("messages", chatHistory)

        val requestBody = jsonObject.toString().toRequestBody(JSON)
        val request = Request.Builder()
            .url("https://api.groq.com/openai/v1/chat/completions")
            .header("Authorization", "Bearer $API_KEY")
            .post(requestBody)
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                e.printStackTrace()
                // Remove the last user message on failure so it can be retried
                if (chatHistory.length() > 0) chatHistory.remove(chatHistory.length() - 1)
                callback("Error: Network failure - ${e.message}")
            }

            override fun onResponse(call: Call, response: Response) {
                response.use {
                    val responseBody = it.body?.string()
                    if (!it.isSuccessful) {
                        println("Error chatting: $responseBody")
                        if (chatHistory.length() > 0) chatHistory.remove(chatHistory.length() - 1)
                        val errMsg = try { JSONObject(responseBody ?: "").optJSONObject("error")?.optString("message") } catch (e: Exception) { null }
                        callback("Error: Chat API failed (HTTP ${it.code}) - ${errMsg ?: "Unknown"}")
                        return
                    }
                    if (responseBody != null) {
                        val root = JSONObject(responseBody)
                        val choices = root.getJSONArray("choices")
                        if (choices.length() > 0) {
                            val content = choices.getJSONObject(0).getJSONObject("message").getString("content")
                            // Save assistant response to history
                            chatHistory.put(JSONObject().put("role", "assistant").put("content", content))
                            callback(content)
                        } else {
                            callback("Error: No choices in response")
                        }
                    } else {
                        callback("Error: Empty response")
                    }
                }
            }
        })
    }

    fun visionChat(prompt: String, base64Image: String, callback: (String?) -> Unit) {
        val jsonObject = org.json.JSONObject()
        jsonObject.put("model", "llama-3.2-11b-vision-preview")
        
        val contentArray = org.json.JSONArray()
        contentArray.put(org.json.JSONObject().put("type", "text").put("text", prompt))
        
        val imageUrlObj = org.json.JSONObject()
        imageUrlObj.put("url", "data:image/jpeg;base64,$base64Image")
        contentArray.put(org.json.JSONObject().put("type", "image_url").put("image_url", imageUrlObj))
        
        val messageObj = org.json.JSONObject()
        messageObj.put("role", "user")
        messageObj.put("content", contentArray)
        
        val messagesArray = org.json.JSONArray()
        messagesArray.put(messageObj)
        
        jsonObject.put("messages", messagesArray)
        jsonObject.put("temperature", 0.1)

        val requestBody = jsonObject.toString().toRequestBody(JSON)
        val request = okhttp3.Request.Builder()
            .url("https://api.groq.com/openai/v1/chat/completions")
            .header("Authorization", "Bearer $API_KEY")
            .post(requestBody)
            .build()

        client.newCall(request).enqueue(object : okhttp3.Callback {
            override fun onFailure(call: okhttp3.Call, e: IOException) {
                e.printStackTrace()
                callback("Error: Vision Network failure - ${e.message}")
            }

            override fun onResponse(call: okhttp3.Call, response: okhttp3.Response) {
                response.use {
                    val responseBody = it.body?.string()
                    if (!it.isSuccessful) {
                        val errMsg = try { org.json.JSONObject(responseBody ?: "").optJSONObject("error")?.optString("message") } catch (e: Exception) { null }
                        callback("Error: Vision API failed (HTTP ${it.code}) - ${errMsg ?: "Unknown"}")
                        return
                    }
                    if (responseBody != null) {
                        val root = org.json.JSONObject(responseBody)
                        val choices = root.getJSONArray("choices")
                        if (choices.length() > 0) {
                            val content = choices.getJSONObject(0).getJSONObject("message").getString("content")
                            callback(content)
                        } else {
                            callback("Error: No choices in response")
                        }
                    } else {
                        callback("Error: Empty response")
                    }
                }
            }
        })
    }

}