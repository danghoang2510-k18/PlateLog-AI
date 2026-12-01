package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.AiDishSuggestion
import com.example.data.model.RecipeIngredient
import com.example.data.model.RecipeStep
import com.example.data.model.ScannedIngredientDraft
import com.example.data.model.UserRecipe
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

class BepAiRepository {

    companion object {
        private const val TAG = "BepAiRepository"
        private const val MODEL_NAME = "gemini-3.8-flash"
        private const val TIMEOUT_MS = 60_000L
    }

    private val ingredientSchema = Schema.obj(
        properties = mapOf(
            "ingredients" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(description = "Tên nguyên liệu tiếng Việt ngắn gọn"),
                        "quantity" to Schema.string(description = "Ước lượng định lượng ví dụ 300g, 2 quả"),
                        "category" to Schema.enumeration(
                            values = listOf("Tươi sống", "Rau củ", "Gia vị", "Khác"),
                            description = "Nhóm nguyên liệu"
                        ),
                        "freshness" to Schema.string(description = "Trạng thái ví dụ Tươi mới hoặc Dùng sớm")
                    )
                ),
                description = "Danh sách nguyên liệu nhận diện được"
            )
        )
    )

    private val suggestionsSchema = Schema.obj(
        properties = mapOf(
            "recipes" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Tên món ăn Việt Nam hấp dẫn"),
                        "story" to Schema.string(description = "Mô tả ngắn 1-2 câu"),
                        "category" to Schema.string(description = "Món mặn, Canh & Lẩu, Món xào, Bữa sáng, hoặc Ăn vặt"),
                        "difficulty" to Schema.enumeration(
                            values = listOf("Dễ", "Trung bình", "Khó")
                        ),
                        "prepMinutes" to Schema.integer(),
                        "cookMinutes" to Schema.integer(),
                        "servings" to Schema.integer(),
                        "calories" to Schema.integer(),
                        "matchPercent" to Schema.integer(description = "Phần trăm khớp nguyên liệu 60-100"),
                        "imageKey" to Schema.enumeration(
                            values = listOf(
                                "thit_kho_tau",
                                "canh_chua",
                                "trung_ca_chua",
                                "thit_xao_ca_rot",
                                "banh_xeo_rau_muong",
                                "mam_com_ca_kho"
                            )
                        ),
                        "savingsLabel" to Schema.string(description = "Ví dụ: Tiết kiệm 45.000đ"),
                        "missingIngredientsText" to Schema.string(description = "Ví dụ: Đủ 100% nguyên liệu hoặc Thiếu: Hành lá"),
                        "substitutionTip" to Schema.string(description = "Mẹo thay thế nguyên liệu thông minh"),
                        "aiTip" to Schema.string(description = "Bí quyết đầu bếp BếpAI"),
                        "ingredients" to Schema.array(
                            items = Schema.obj(
                                properties = mapOf(
                                    "name" to Schema.string(),
                                    "amount" to Schema.string(),
                                    "unit" to Schema.string(),
                                    "owned" to Schema.boolean()
                                )
                            )
                        ),
                        "steps" to Schema.array(
                            items = Schema.obj(
                                properties = mapOf(
                                    "stepNumber" to Schema.integer(),
                                    "title" to Schema.string(),
                                    "instruction" to Schema.string(),
                                    "durationSeconds" to Schema.integer(),
                                    "heatLevel" to Schema.string(),
                                    "tip" to Schema.string()
                                )
                            )
                        )
                    )
                )
            )
        )
    )

    private val autofillSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(),
            "story" to Schema.string(),
            "category" to Schema.string(),
            "difficulty" to Schema.enumeration(values = listOf("Dễ", "Trung bình", "Khó")),
            "prepMinutes" to Schema.integer(),
            "cookMinutes" to Schema.integer(),
            "servings" to Schema.integer(),
            "calories" to Schema.integer(),
            "aiTip" to Schema.string(),
            "ingredients" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(),
                        "amount" to Schema.string(),
                        "unit" to Schema.string()
                    )
                )
            ),
            "steps" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "stepNumber" to Schema.integer(),
                        "title" to Schema.string(),
                        "instruction" to Schema.string(),
                        "durationSeconds" to Schema.integer(),
                        "heatLevel" to Schema.string(),
                        "tip" to Schema.string()
                    )
                )
            )
        )
    )

    private val ingredientModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = ingredientSchema
            }
        )
    }

    private val suggestionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = suggestionsSchema
            }
        )
    }

    private val autofillModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = autofillSchema
            }
        )
    }

    private val chatModel by lazy {
        Firebase.ai.generativeModel(modelName = MODEL_NAME)
    }

    suspend fun analyzeIngredientsFromImage(bitmap: Bitmap): Result<List<ScannedIngredientDraft>> {
        return try {
            val scaled = scaleBitmapIfNeeded(bitmap, maxDim = 1024)
            val response = withTimeout(TIMEOUT_MS) {
                ingredientModel.generateContent(
                    content {
                        image(scaled)
                        text(
                            "Bạn là chuyên gia nhận diện thực phẩm BếpAI. Hãy liệt kê tối đa 10 nguyên liệu " +
                                "nấu ăn nhìn thấy trong ảnh bằng tiếng Việt tự nhiên, kèm ước lượng định lượng và nhóm phù hợp."
                        )
                    }
                )
            }
            val raw = response.text ?: throw IllegalStateException("Trợ lý AI không trả về dữ liệu.")
            val root = JSONObject(raw)
            val arr = root.optJSONArray("ingredients") ?: JSONArray()
            val list = (0 until arr.length()).map { idx ->
                val obj = arr.getJSONObject(idx)
                ScannedIngredientDraft(
                    name = obj.optString("name").ifBlank { "Nguyên liệu" },
                    quantity = obj.optString("quantity").ifBlank { "Vừa đủ" },
                    category = obj.optString("category").ifBlank { "Tươi sống" },
                    freshness = obj.optString("freshness").ifBlank { "Tươi mới" }
                )
            }
            if (list.isEmpty()) {
                Result.failure(IllegalStateException("Không nhận diện được nguyên liệu rõ ràng trong ảnh. Hãy thử góc chụp sáng hơn."))
            } else {
                Result.success(list)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Image recognition timed out", e)
            Result.failure(IllegalStateException("Phân tích ảnh quá thời gian (60s). Vui lòng thử lại."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Image recognition failed", e)
            Result.failure(e)
        }
    }

    suspend fun suggestRecipesFromIngredients(
        ingredients: List<String>,
        pantrySpices: List<String>,
        tasteFilter: String
    ): Result<List<AiDishSuggestion>> {
        return try {
            val prompt = buildString {
                appendLine("Bạn là BếpAI - Trợ lý đầu bếp Việt Nam thông minh.")
                appendLine("Nguyên liệu chính hiện có: ${ingredients.joinToString(", ")}.")
                if (pantrySpices.isNotEmpty()) {
                    appendLine("Gia vị sẵn có: ${pantrySpices.joinToString(", ")}.")
                }
                if (tasteFilter.isNotBlank()) {
                    appendLine("Ưu tiên phong cách nấu: $tasteFilter.")
                }
                appendLine("Hãy đề xuất đúng 3 món ăn Việt Nam ngon, thực tế, tận dụng tối đa nguyên liệu trên.")
                appendLine("Mỗi món cần có đầy đủ bước nấu chi tiết, thời gian giây cho từng bước, mẹo nấu và gợi ý thay thế nếu thiếu đồ.")
            }

            val response = withTimeout(TIMEOUT_MS) {
                suggestionModel.generateContent(prompt)
            }
            val raw = response.text ?: throw IllegalStateException("Mô hình AI trả về dữ liệu trống.")
            val root = JSONObject(raw)
            val arr = root.optJSONArray("recipes") ?: JSONArray()
            val suggestions = (0 until arr.length()).map { idx ->
                val obj = arr.getJSONObject(idx)
                val ingArr = obj.optJSONArray("ingredients") ?: JSONArray()
                val recipeIngredients = (0 until ingArr.length()).map { i ->
                    val item = ingArr.getJSONObject(i)
                    RecipeIngredient(
                        name = item.optString("name"),
                        amount = item.optString("amount", "1"),
                        unit = item.optString("unit", "phần"),
                        owned = item.optBoolean("owned", true)
                    )
                }
                val stepArr = obj.optJSONArray("steps") ?: JSONArray()
                val recipeSteps = (0 until stepArr.length()).mapIndexed { sIdx, _ ->
                    val s = stepArr.getJSONObject(sIdx)
                    RecipeStep(
                        stepNumber = s.optInt("stepNumber", sIdx + 1).coerceAtLeast(1),
                        title = s.optString("title", "Bước ${sIdx + 1}"),
                        instruction = s.optString("instruction"),
                        durationSeconds = s.optInt("durationSeconds", 180).coerceIn(30, 3600),
                        heatLevel = s.optString("heatLevel", "Lửa vừa"),
                        tip = s.optString("tip")
                    )
                }
                val recipe = UserRecipe(
                    id = "ai_${System.currentTimeMillis()}_$idx",
                    title = obj.optString("title", "Món ngon BếpAI"),
                    story = obj.optString("story"),
                    category = obj.optString("category", "Món mặn"),
                    difficulty = obj.optString("difficulty", "Dễ"),
                    prepMinutes = obj.optInt("prepMinutes", 10).coerceIn(1, 120),
                    cookMinutes = obj.optInt("cookMinutes", 20).coerceIn(1, 240),
                    servings = obj.optInt("servings", 2).coerceIn(1, 12),
                    calories = obj.optInt("calories", 380).coerceIn(50, 2500),
                    rating = 4.9,
                    matchPercent = obj.optInt("matchPercent", 90).coerceIn(50, 100),
                    imageKey = obj.optString("imageKey", "mam_com_ca_kho"),
                    authorName = "Trợ lý BếpAI",
                    aiTip = obj.optString("aiTip"),
                    source = "ai",
                    favorite = false,
                    ingredients = recipeIngredients,
                    steps = recipeSteps,
                    tags = listOf("Gợi ý AI", tasteFilter.ifBlank { "Cơm nhà" })
                )
                AiDishSuggestion(
                    recipe = recipe,
                    savingsLabel = obj.optString("savingsLabel", "Tận dụng tủ lạnh"),
                    missingIngredientsText = obj.optString("missingIngredientsText", "Đủ nguyên liệu cơ bản"),
                    substitutionTip = obj.optString("substitutionTip")
                )
            }
            Result.success(suggestions)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Recipe suggestion timed out", e)
            Result.failure(IllegalStateException("Gợi ý món ăn quá thời gian (60s). Vui lòng thử lại."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Recipe suggestion failed", e)
            Result.failure(e)
        }
    }

    suspend fun autofillRecipeDraft(dishTitle: String): Result<UserRecipe> {
        return try {
            val prompt = "Hãy soạn công thức nấu món '$dishTitle' chuẩn vị Việt Nam bằng tiếng Việt, " +
                "đầy đủ nguyên liệu định lượng rõ ràng, các bước nấu chi tiết kèm thời gian (giây) và mẹo đầu bếp."
            val response = withTimeout(TIMEOUT_MS) {
                autofillModel.generateContent(prompt)
            }
            val raw = response.text ?: throw IllegalStateException("Trợ lý AI không trả về dữ liệu.")
            val obj = JSONObject(raw)
            val ingArr = obj.optJSONArray("ingredients") ?: JSONArray()
            val ingredients = (0 until ingArr.length()).map { i ->
                val item = ingArr.getJSONObject(i)
                RecipeIngredient(
                    name = item.optString("name"),
                    amount = item.optString("amount", "1"),
                    unit = item.optString("unit", "phần"),
                    owned = true
                )
            }
            val stepArr = obj.optJSONArray("steps") ?: JSONArray()
            val steps = (0 until stepArr.length()).mapIndexed { sIdx, _ ->
                val s = stepArr.getJSONObject(sIdx)
                RecipeStep(
                    stepNumber = s.optInt("stepNumber", sIdx + 1).coerceAtLeast(1),
                    title = s.optString("title", "Bước ${sIdx + 1}"),
                    instruction = s.optString("instruction"),
                    durationSeconds = s.optInt("durationSeconds", 180).coerceIn(30, 3600),
                    heatLevel = s.optString("heatLevel", "Lửa vừa"),
                    tip = s.optString("tip")
                )
            }
            Result.success(
                UserRecipe(
                    title = obj.optString("title", dishTitle),
                    story = obj.optString("story"),
                    category = obj.optString("category", "Món mặn"),
                    difficulty = obj.optString("difficulty", "Dễ"),
                    prepMinutes = obj.optInt("prepMinutes", 10).coerceIn(1, 180),
                    cookMinutes = obj.optInt("cookMinutes", 20).coerceIn(1, 240),
                    servings = obj.optInt("servings", 2).coerceIn(1, 12),
                    calories = obj.optInt("calories", 420).coerceIn(50, 2500),
                    aiTip = obj.optString("aiTip"),
                    source = "user",
                    ingredients = ingredients,
                    steps = steps,
                    tags = listOf("Tự động BếpAI")
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Autofill timed out", e)
            Result.failure(IllegalStateException("Tự động điền quá thời gian (60s)."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Autofill failed", e)
            Result.failure(e)
        }
    }

    fun streamChefChat(userMessage: String, contextSummary: String): Flow<String> = flow {
        val prompt = """
            Bạn là Trợ lý BếpAI - chuyên gia ẩm thực Việt Nam thân thiện, ngắn gọn và thực tế.
            Bối cảnh tủ lạnh / thực đơn hiện tại: $contextSummary
            Câu hỏi của người dùng: $userMessage
            Trả lời bằng tiếng Việt rõ ràng, có gạch đầu dòng dễ đọc và mẹo áp dụng ngay trong bếp.
        """.trimIndent()

        val accumulated = StringBuilder()
        withTimeout(TIMEOUT_MS) {
            chatModel.generateContentStream(prompt).collect { chunk ->
                val piece = chunk.text.orEmpty()
                if (piece.isNotEmpty()) {
                    accumulated.append(piece)
                    emit(accumulated.toString())
                }
            }
        }
    }

    private fun scaleBitmapIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= maxDim && height <= maxDim) return bitmap
        val ratio = minOf(maxDim.toFloat() / width, maxDim.toFloat() / height)
        val newW = (width * ratio).toInt().coerceAtLeast(1)
        val newH = (height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }
}
