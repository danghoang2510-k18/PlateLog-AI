package com.example.ui.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.R
import com.example.data.model.AiDishSuggestion
import com.example.data.model.UserRecipe
import com.example.databinding.ItemAiSuggestionBinding
import com.example.databinding.ItemRecipeFeaturedBinding
import com.example.databinding.ItemRecipeGridBinding
import com.example.util.ImageLoaderHelper

class FeaturedRecipeAdapter(
    private val onRecipeClick: (UserRecipe) -> Unit,
    private val onFavoriteClick: (UserRecipe) -> Unit
) : ListAdapter<UserRecipe, FeaturedRecipeAdapter.Holder>(RecipeDiff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val binding = ItemRecipeFeaturedBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return Holder(binding)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = getItem(position)
        with(holder.binding) {
            ImageLoaderHelper.loadRecipeImage(ivRecipeImage, item.imageKey)
            tvMatchBadge.text = "${item.matchPercent}% hợp"
            tvRecipeTitle.text = item.title
            tvRecipeMeta.text = "⏱ ${item.totalMinutes}p • ⭐ ${item.rating} • ${item.difficulty}"
            btnItemFavorite.setImageResource(
                if (item.favorite) R.drawable.ic_heart_filled else R.drawable.ic_heart_outline
            )
            root.setOnClickListener { onRecipeClick(item) }
            btnItemFavorite.setOnClickListener { onFavoriteClick(item) }
        }
    }

    class Holder(val binding: ItemRecipeFeaturedBinding) : RecyclerView.ViewHolder(binding.root)
}

class GridRecipeAdapter(
    private val onRecipeClick: (UserRecipe) -> Unit,
    private val onFavoriteClick: (UserRecipe) -> Unit
) : ListAdapter<UserRecipe, GridRecipeAdapter.Holder>(RecipeDiff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val binding = ItemRecipeGridBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return Holder(binding)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = getItem(position)
        with(holder.binding) {
            ImageLoaderHelper.loadRecipeImage(ivRecipeImage, item.imageKey)
            tvMatchBadge.text = "${item.matchPercent}% hợp"
            tvRecipeTitle.text = item.title
            tvRecipeMeta.text = "⏱ ${item.totalMinutes}p • ${item.difficulty}"
            btnItemFavorite.setImageResource(
                if (item.favorite) R.drawable.ic_heart_filled else R.drawable.ic_heart_outline
            )
            root.setOnClickListener { onRecipeClick(item) }
            btnItemFavorite.setOnClickListener { onFavoriteClick(item) }
        }
    }

    class Holder(val binding: ItemRecipeGridBinding) : RecyclerView.ViewHolder(binding.root)
}

class AiSuggestionAdapter(
    private val onDetailClick: (UserRecipe) -> Unit,
    private val onCookClick: (UserRecipe) -> Unit,
    private val onFavoriteClick: (UserRecipe) -> Unit
) : ListAdapter<AiDishSuggestion, AiSuggestionAdapter.Holder>(SuggestionDiff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val binding = ItemAiSuggestionBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return Holder(binding)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = getItem(position)
        val recipe = item.recipe
        with(holder.binding) {
            ImageLoaderHelper.loadRecipeImage(ivSuggestionImage, recipe.imageKey)
            tvSuggestionMatch.text = "Khớp ${recipe.matchPercent}%"
            tvSuggestionSavings.text = item.savingsLabel.ifBlank { "Tận dụng tủ lạnh" }
            tvSuggestionTitle.text = recipe.title
            tvSuggestionMeta.text = "⏱ ${recipe.totalMinutes}p • ${recipe.difficulty} • ${recipe.calories} Kcal"
            tvSuggestionMissing.text = item.missingIngredientsText
            tvSuggestionSubTip.text = if (item.substitutionTip.isNotBlank()) {
                "Mẹo thay thế AI: ${item.substitutionTip}"
            } else {
                "Bí quyết BếpAI: ${recipe.aiTip.ifBlank { "Nấu lửa vừa để giữ trọn hương vị." }}"
            }
            btnSuggestionFavorite.setImageResource(
                if (recipe.favorite) R.drawable.ic_heart_filled else R.drawable.ic_heart_outline
            )
            btnSuggestionDetail.setOnClickListener { onDetailClick(recipe) }
            btnSuggestionCook.setOnClickListener { onCookClick(recipe) }
            btnSuggestionFavorite.setOnClickListener { onFavoriteClick(recipe) }
            root.setOnClickListener { onDetailClick(recipe) }
        }
    }

    class Holder(val binding: ItemAiSuggestionBinding) : RecyclerView.ViewHolder(binding.root)
}

private object RecipeDiff : DiffUtil.ItemCallback<UserRecipe>() {
    override fun areItemsTheSame(oldItem: UserRecipe, newItem: UserRecipe): Boolean = oldItem.id == newItem.id
    override fun areContentsTheSame(oldItem: UserRecipe, newItem: UserRecipe): Boolean = oldItem == newItem
}

private object SuggestionDiff : DiffUtil.ItemCallback<AiDishSuggestion>() {
    override fun areItemsTheSame(oldItem: AiDishSuggestion, newItem: AiDishSuggestion): Boolean =
        oldItem.recipe.id == newItem.recipe.id

    override fun areContentsTheSame(oldItem: AiDishSuggestion, newItem: AiDishSuggestion): Boolean =
        oldItem == newItem
}
