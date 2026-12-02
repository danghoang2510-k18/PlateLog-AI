package com.example.ui.fragment

import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import coil.load
import com.example.data.model.RecipeIngredient
import com.example.data.model.RecipeStep
import com.example.data.model.UiState
import com.example.data.model.UserRecipe
import com.example.databinding.FragmentCreateRecipeBinding
import com.example.ui.navigation.AppNavigator
import kotlinx.coroutines.launch

class CreateRecipeFragment : Fragment() {

    private var _binding: FragmentCreateRecipeBinding? = null
    private val binding get() = _binding!!

    private var selectedImageKey: String = "banh_xeo_rau_muong"

    private val coverPickerLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            selectedImageKey = "banh_xeo_rau_muong" // Keep compact Firestore key while previewing picked image
            binding.ivCreateCover.load(uri) { crossfade(true) }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCreateRecipeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val navigator = activity as? AppNavigator ?: return
        val vm = navigator.currentViewModel() ?: return
        vm.resetAutofillState()

        binding.btnBack.setOnClickListener { navigator.popBack() }

        binding.cardCoverPicker.setOnClickListener {
            coverPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }

        binding.btnAiAutofill.setOnClickListener {
            val title = binding.etRecipeTitle.text?.toString().orEmpty().trim()
            vm.autofillRecipeFromTitle(title)
        }

        binding.btnPublishRecipe.setOnClickListener {
            val title = binding.etRecipeTitle.text?.toString().orEmpty().trim()
            if (title.isEmpty()) {
                navigator.showMessage("Vui lòng nhập tên món ăn.")
                return@setOnClickListener
            }
            val story = binding.etRecipeStory.text?.toString().orEmpty().trim()
            val prep = binding.etPrepMinutes.text?.toString()?.toIntOrNull()?.coerceIn(1, 300) ?: 10
            val cook = binding.etCookMinutes.text?.toString()?.toIntOrNull()?.coerceIn(1, 300) ?: 20
            val servings = binding.etServings.text?.toString()?.toIntOrNull()?.coerceIn(1, 20) ?: 2
            val difficulty = when (binding.chipGroupDifficulty.checkedChipId) {
                binding.chipDiffMedium.id -> "Trung bình"
                binding.chipDiffHard.id -> "Khó"
                else -> "Dễ"
            }

            val ingredients = binding.etIngredientsMultiline.text?.toString().orEmpty()
                .lines()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .map { line ->
                    val parts = line.split("-", limit = 2)
                    RecipeIngredient(
                        name = parts[0].trim(),
                        amount = parts.getOrNull(1)?.trim().orEmpty().ifBlank { "1" },
                        unit = "",
                        owned = true
                    )
                }

            val steps = binding.etStepsMultiline.text?.toString().orEmpty()
                .lines()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .mapIndexed { idx, line ->
                    RecipeStep(
                        stepNumber = idx + 1,
                        title = "Bước ${idx + 1}",
                        instruction = line.removePrefix("${idx + 1}.").trim(),
                        durationSeconds = 180,
                        heatLevel = "Lửa vừa"
                    )
                }

            val recipe = UserRecipe(
                title = title,
                story = story,
                category = "Món mặn",
                difficulty = difficulty,
                prepMinutes = prep,
                cookMinutes = cook,
                servings = servings,
                calories = 420,
                rating = 5.0,
                matchPercent = 100,
                imageKey = selectedImageKey,
                authorName = (vm.profileState.value as? UiState.Success)?.data?.displayName ?: "Tôi",
                aiTip = binding.etRecipeTip.text?.toString().orEmpty().trim(),
                source = "user",
                favorite = true,
                ingredients = ingredients.ifEmpty {
                    listOf(RecipeIngredient("Nguyên liệu chính", "1", "phần", true))
                },
                steps = steps.ifEmpty {
                    listOf(RecipeStep(1, "Chế biến", "Chế biến theo khẩu vị gia đình.", 300, "Lửa vừa"))
                },
                tags = listOf("Tự nấu", "Cơm nhà")
            )

            binding.btnPublishRecipe.isEnabled = false
            vm.publishRecipe(recipe) {
                if (isAdded) {
                    vm.selectRecipe(recipe)
                    navigator.popBack()
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                vm.aiAutofillState.collect { state ->
                    val loading = state is UiState.Loading
                    binding.progressAutofill.visibility = if (loading) View.VISIBLE else View.GONE
                    binding.btnAiAutofill.isEnabled = !loading
                    if (state is UiState.Success) {
                        val draft = state.data
                        binding.etRecipeStory.setText(draft.story)
                        binding.etPrepMinutes.setText(draft.prepMinutes.toString())
                        binding.etCookMinutes.setText(draft.cookMinutes.toString())
                        binding.etServings.setText(draft.servings.toString())
                        binding.etRecipeTip.setText(draft.aiTip)
                        when (draft.difficulty) {
                            "Trung bình" -> binding.chipDiffMedium.isChecked = true
                            "Khó" -> binding.chipDiffHard.isChecked = true
                            else -> binding.chipDiffEasy.isChecked = true
                        }
                        binding.etIngredientsMultiline.setText(
                            draft.ingredients.joinToString("\n") {
                                "${it.name} - ${it.amount} ${it.unit}".trim()
                            }
                        )
                        binding.etStepsMultiline.setText(
                            draft.steps.joinToString("\n") {
                                "${it.stepNumber}. ${it.instruction}"
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
