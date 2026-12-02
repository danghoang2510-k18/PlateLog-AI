package com.example.ui.adapter

import android.graphics.Paint
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.R
import com.example.data.model.AppNotification
import com.example.data.model.ChefChatMessage
import com.example.data.model.CommunityPost
import com.example.data.model.PantryIngredient
import com.example.data.model.RecipeCollection
import com.example.data.model.ShoppingItem
import com.example.databinding.ItemChatMessageBinding
import com.example.databinding.ItemCollectionCardBinding
import com.example.databinding.ItemCommunityPostBinding
import com.example.databinding.ItemNotificationBinding
import com.example.databinding.ItemPantryRowBinding
import com.example.databinding.ItemShoppingBinding
import com.example.util.ImageLoaderHelper

class PantryIngredientAdapter(
    private val onToggleSelected: (PantryIngredient) -> Unit,
    private val onDelete: (PantryIngredient) -> Unit
) : ListAdapter<PantryIngredient, PantryIngredientAdapter.Holder>(PantryDiff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val binding = ItemPantryRowBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return Holder(binding)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = getItem(position)
        with(holder.binding) {
            cbIngredientSelected.setOnCheckedChangeListener(null)
            cbIngredientSelected.isChecked = item.selected
            tvIngredientName.text = item.name
            tvIngredientMeta.text = "${item.quantity} • ${item.category} • ${item.freshness}"
            cbIngredientSelected.setOnCheckedChangeListener { _, _ -> onToggleSelected(item) }
            btnDeleteIngredient.setOnClickListener { onDelete(item) }
        }
    }

    class Holder(val binding: ItemPantryRowBinding) : RecyclerView.ViewHolder(binding.root)
}

class CollectionAdapter(
    private val onClick: (RecipeCollection) -> Unit
) : ListAdapter<RecipeCollection, CollectionAdapter.Holder>(CollectionDiff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val binding = ItemCollectionCardBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return Holder(binding)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = getItem(position)
        with(holder.binding) {
            ImageLoaderHelper.loadRecipeImage(ivCollectionCover, item.coverKey)
            tvCollectionTitle.text = item.title
            tvCollectionSubtitle.text = item.subtitle.ifBlank { "Bộ sưu tập BếpAI" }
            tvCollectionCount.text = "${item.recipeCount} công thức"
            root.setOnClickListener { onClick(item) }
        }
    }

    class Holder(val binding: ItemCollectionCardBinding) : RecyclerView.ViewHolder(binding.root)
}

class ShoppingItemAdapter(
    private val onToggleChecked: (ShoppingItem) -> Unit,
    private val onDelete: (ShoppingItem) -> Unit
) : ListAdapter<ShoppingItem, ShoppingItemAdapter.Holder>(ShoppingDiff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val binding = ItemShoppingBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return Holder(binding)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = getItem(position)
        with(holder.binding) {
            cbShoppingChecked.setOnCheckedChangeListener(null)
            cbShoppingChecked.isChecked = item.checked
            tvShoppingName.text = item.name
            tvShoppingName.paintFlags = if (item.checked) {
                tvShoppingName.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
            } else {
                tvShoppingName.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
            }
            tvShoppingMeta.text = listOf(item.amount, item.recipeTitle)
                .filter { it.isNotBlank() }
                .joinToString(" • ")
                .ifBlank { "Cần mua" }
            cbShoppingChecked.setOnCheckedChangeListener { _, _ -> onToggleChecked(item) }
            btnDeleteShopping.setOnClickListener { onDelete(item) }
        }
    }

    class Holder(val binding: ItemShoppingBinding) : RecyclerView.ViewHolder(binding.root)
}

class CommunityPostAdapter(
    private val onLikeClick: (CommunityPost) -> Unit,
    private val onBookmarkClick: (CommunityPost) -> Unit,
    private val onRecipeClick: (CommunityPost) -> Unit
) : ListAdapter<CommunityPost, CommunityPostAdapter.Holder>(PostDiff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val binding = ItemCommunityPostBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return Holder(binding)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = getItem(position)
        val ctx = holder.binding.root.context
        with(holder.binding) {
            tvPostAuthor.text = item.authorName
            tvPostBadge.text = "${item.authorBadge} • ${item.hashtag}".trim()
            ImageLoaderHelper.loadRecipeImage(ivPostImage, item.imageKey)
            tvPostCaption.text = item.caption
            if (item.recipeTitle.isNotBlank()) {
                tvPostRecipeLink.visibility = View.VISIBLE
                tvPostRecipeLink.text = "Công thức: ${item.recipeTitle}"
            } else {
                tvPostRecipeLink.visibility = View.GONE
            }
            btnPostLike.text = "${item.likesCount} Yêu thích"
            btnPostLike.setIconResource(
                if (item.liked) R.drawable.ic_heart_filled else R.drawable.ic_heart_outline
            )
            btnPostBookmark.setColorFilter(
                ContextCompat.getColor(
                    ctx,
                    if (item.bookmarked) R.color.primary else R.color.text_secondary
                )
            )
            btnPostLike.setOnClickListener { onLikeClick(item) }
            btnPostBookmark.setOnClickListener { onBookmarkClick(item) }
            tvPostRecipeLink.setOnClickListener { onRecipeClick(item) }
        }
    }

    class Holder(val binding: ItemCommunityPostBinding) : RecyclerView.ViewHolder(binding.root)
}

class NotificationAdapter(
    private val onNotificationClick: (AppNotification) -> Unit
) : ListAdapter<AppNotification, NotificationAdapter.Holder>(NotificationDiff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val binding = ItemNotificationBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return Holder(binding)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = getItem(position)
        with(holder.binding) {
            tvNotifTitle.text = item.title
            tvNotifBody.text = item.body
            viewNotifDot.visibility = if (item.unread) View.VISIBLE else View.GONE
            tvNotifAction.visibility = if (item.actionLabel.isNotBlank()) View.VISIBLE else View.GONE
            tvNotifAction.text = "${item.actionLabel} →"
            ivNotifIcon.setImageResource(
                when (item.category) {
                    "community" -> R.drawable.ic_heart_filled
                    "challenge" -> R.drawable.ic_flame
                    else -> R.drawable.ic_sparkle
                }
            )
            root.setOnClickListener { onNotificationClick(item) }
        }
    }

    class Holder(val binding: ItemNotificationBinding) : RecyclerView.ViewHolder(binding.root)
}

class ChefChatAdapter : ListAdapter<ChefChatMessage, ChefChatAdapter.Holder>(ChatDiff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val binding = ItemChatMessageBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return Holder(binding)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = getItem(position)
        val ctx = holder.binding.root.context
        with(holder.binding) {
            val lp = tvChatBubble.layoutParams as LinearLayout.LayoutParams
            lp.gravity = if (item.senderIsUser) Gravity.END else Gravity.START
            tvChatBubble.layoutParams = lp
            tvChatBubble.text = if (item.streaming && item.text.isEmpty()) "BếpAI đang trả lời..." else item.text
            tvChatBubble.setBackgroundResource(
                if (item.senderIsUser) R.drawable.bg_pill_primary else R.drawable.bg_tip_box
            )
            tvChatBubble.setTextColor(
                ContextCompat.getColor(
                    ctx,
                    if (item.senderIsUser) R.color.white else R.color.text_primary
                )
            )
        }
    }

    class Holder(val binding: ItemChatMessageBinding) : RecyclerView.ViewHolder(binding.root)
}

private object PantryDiff : DiffUtil.ItemCallback<PantryIngredient>() {
    override fun areItemsTheSame(a: PantryIngredient, b: PantryIngredient) = a.id == b.id
    override fun areContentsTheSame(a: PantryIngredient, b: PantryIngredient) = a == b
}

private object CollectionDiff : DiffUtil.ItemCallback<RecipeCollection>() {
    override fun areItemsTheSame(a: RecipeCollection, b: RecipeCollection) = a.id == b.id
    override fun areContentsTheSame(a: RecipeCollection, b: RecipeCollection) = a == b
}

private object ShoppingDiff : DiffUtil.ItemCallback<ShoppingItem>() {
    override fun areItemsTheSame(a: ShoppingItem, b: ShoppingItem) = a.id == b.id
    override fun areContentsTheSame(a: ShoppingItem, b: ShoppingItem) = a == b
}

private object PostDiff : DiffUtil.ItemCallback<CommunityPost>() {
    override fun areItemsTheSame(a: CommunityPost, b: CommunityPost) = a.id == b.id
    override fun areContentsTheSame(a: CommunityPost, b: CommunityPost) = a == b
}

private object NotificationDiff : DiffUtil.ItemCallback<AppNotification>() {
    override fun areItemsTheSame(a: AppNotification, b: AppNotification) = a.id == b.id
    override fun areContentsTheSame(a: AppNotification, b: AppNotification) = a == b
}

private object ChatDiff : DiffUtil.ItemCallback<ChefChatMessage>() {
    override fun areItemsTheSame(a: ChefChatMessage, b: ChefChatMessage) = a.id == b.id
    override fun areContentsTheSame(a: ChefChatMessage, b: ChefChatMessage) = a == b
}
