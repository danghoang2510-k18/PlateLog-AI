package com.example.ui.fragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.R
import com.example.data.model.UserRecipe
import com.example.databinding.FragmentRecipeDetailBinding
import com.example.databinding.ItemDetailIngredientBinding
import com.example.databinding.ItemDetailStepBinding
import com.example.ui.navigation.AppNavigator
import com.example.util.ImageLoaderHelper
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class RecipeDetailFragment : Fragment() {

    private var _binding: FragmentRecipeDetailBinding? = null
    private val binding get() = _binding!!

    private var currentServings: Int = 2
    private var activeRecipe: UserRecipe? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentRecipeDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val navigator = activity as? AppNavigator ?: return
        val vm = navigator.currentViewModel() ?: return

        binding.btnBack.setOnClickListener { navigator.popBack() }

        binding.btnFavorite.setOnClickListener {
            activeRecipe?.let { vm.toggleFavorite(it) }
        }

        binding.btnServingsMinus.setOnClickListener {
            if (currentServings > 1) {
                currentServings--
                activeRecipe?.let { renderIngredientsAndServings(it) }
            }
        }

        binding.btnServingsPlus.setOnClickListener {
            if (currentServings < 20) {
                currentServings++
                activeRecipe?.let { renderIngredientsAndServings(it) }
            }
        }

        binding.btnAddToShopping.setOnClickListener {
            activeRecipe?.let { vm.addMissingIngredientsToShoppingList(it) }
        }

        binding.btnStartCooking.setOnClickListener {
            navigator.openLiveCooking()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                vm.selectedRecipe.collect { recipe ->
                    if (recipe != null) {
                        val isNewRecipe = activeRecipe?.id != recipe.id
                        activeRecipe = recipe
                        if (isNewRecipe) {
                            currentServings = recipe.servings.coerceAtLeast(1)
                        }
                        bindRecipe(recipe)
                    }
                }
            }
        }
    }

    private fun bindRecipe(recipe: UserRecipe) {
        ImageLoaderHelper.loadRecipeImage(binding.ivDetailHero, recipe.imageKey)
        binding.tvDetailMatchBadge.text = "Khớp ${recipe.matchPercent}% tủ lạnh"
        binding.tvDetailCategory.text = "${recipe.category} • ${recipe.difficulty}"
        binding.tvDetailTitle.text = recipe.title
        binding.tvDetailAuthorRating.text = "⭐ ${recipe.rating} • Bởi ${recipe.authorName}"
        binding.tvDetailStory.text = recipe.story.ifBlank {
            "Công thức chuẩn vị Việt Nam được tối ưu bởi BếpAI."
        }
        binding.tvSpecPrep.text = "${recipe.prepMinutes}p"
        binding.tvSpecCook.text = "${recipe.cookMinutes}p"
        binding.tvSpecCalories.text = "${recipe.calories}"
        binding.tvSpecDifficulty.text = recipe.difficulty

        if (recipe.aiTip.isNotBlank()) {
            binding.llDetailAiTip.visibility = View.VISIBLE
            binding.tvDetailAiTip.text = recipe.aiTip
        } else {
            binding.llDetailAiTip.visibility = View.GONE
        }

        binding.btnFavorite.setImageResource(
            if (recipe.favorite) R.drawable.ic_heart_filled else R.drawable.ic_heart_outline
        )

        renderIngredientsAndServings(recipe)
        renderSteps(recipe)
    }

    private fun renderIngredientsAndServings(recipe: UserRecipe) {
        binding.tvServingsValue.text = "$currentServings phần"
        binding.llIngredientsContainer.removeAllViews()
        val baseServings = recipe.servings.coerceAtLeast(1).toFloat()
        val ratio = currentServings / baseServings

        recipe.ingredients.forEach { ing ->
            val rowBinding = ItemDetailIngredientBinding.inflate(
                layoutInflater,
                binding.llIngredientsContainer,
                false
            )
            rowBinding.cbDetailIngredient.isChecked = ing.owned
            rowBinding.tvDetailIngName.text = ing.name
            val scaledAmount = scaleAmount(ing.amount, ratio)
            rowBinding.tvDetailIngAmount.text = "$scaledAmount ${ing.unit}".trim()
            binding.llIngredientsContainer.addView(rowBinding.root)
        }
    }

    private fun renderSteps(recipe: UserRecipe) {
        binding.llStepsContainer.removeAllViews()
        recipe.steps.forEach { step ->
            val stepBinding = ItemDetailStepBinding.inflate(
                layoutInflater,
                binding.llStepsContainer,
                false
            )
            stepBinding.tvStepBadge.text = "Bước ${step.stepNumber}"
            stepBinding.tvStepTitle.text = step.title.ifBlank { "Thực hiện" }
            val mins = (step.durationSeconds / 60).coerceAtLeast(1)
            stepBinding.tvStepTime.text = "${mins}p • ${step.heatLevel}"
            stepBinding.tvStepInstruction.text = step.instruction
            binding.llStepsContainer.addView(stepBinding.root)
        }
    }

    private fun scaleAmount(raw: String, ratio: Float): String {
        val parsed = raw.trim().replace(",", ".").toFloatOrNull() ?: return raw
        val scaled = parsed * ratio
        return if (scaled % 1.0f == 0f || scaled >= 10f) {
            scaled.roundToInt().toString()
        } else {
            String.format("%.1f", scaled).trimEnd('0').trimEnd('.')
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
