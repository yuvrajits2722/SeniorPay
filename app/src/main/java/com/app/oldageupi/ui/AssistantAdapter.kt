package com.app.oldageupi.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.app.oldageupi.R
import com.app.oldageupi.data.AppLang
import com.app.oldageupi.data.ChatRole
import com.app.oldageupi.databinding.ItemChatBotBinding
import com.app.oldageupi.databinding.ItemChatUserBinding

data class UiChatItem(
    val id: String,
    val role: ChatRole,
    val content: String,
    val isStreaming: Boolean = false
)

class AssistantAdapter(
    private val lang: AppLang,
    private val onToggleSpeak: (UiChatItem) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private val items = mutableListOf<UiChatItem>()
    private var activeSpeakingId: String? = null

    fun submitMessages(list: List<UiChatItem>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    fun addItem(item: UiChatItem) {
        items.add(item)
        notifyItemInserted(items.lastIndex)
    }

    fun updateLastAssistantItem(content: String, isStreaming: Boolean, finalId: String? = null) {
        val idx = items.indexOfLast { it.role == ChatRole.ASSISTANT }
        if (idx >= 0) {
            val current = items[idx]
            items[idx] = current.copy(
                id = finalId ?: current.id,
                content = content,
                isStreaming = isStreaming
            )
            notifyItemChanged(idx)
        }
    }

    fun setActiveSpeakingId(id: String?) {
        activeSpeakingId = id
        notifyDataSetChanged()
    }

    override fun getItemViewType(position: Int): Int {
        return if (items[position].role == ChatRole.USER) VIEW_USER else VIEW_BOT
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == VIEW_USER) {
            UserVH(ItemChatUserBinding.inflate(inflater, parent, false))
        } else {
            BotVH(ItemChatBotBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val item = items[position]
        if (holder is UserVH) {
            holder.bind(item)
        } else if (holder is BotVH) {
            holder.bind(item)
        }
    }

    override fun getItemCount(): Int = items.size

    class UserVH(private val binding: ItemChatUserBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: UiChatItem) {
            binding.tvUserMessage.text = item.content
        }
    }

    inner class BotVH(private val binding: ItemChatBotBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: UiChatItem) {
            val ctx = binding.root.context
            binding.tvBotMessage.text = item.content

            if (item.isStreaming || item.content.isBlank()) {
                binding.assistantSpeakButton.visibility = View.GONE
            } else {
                binding.assistantSpeakButton.visibility = View.VISIBLE
                val isPlayingThis = activeSpeakingId == item.id
                if (isPlayingThis) {
                    binding.assistantSpeakButton.setIconResource(R.drawable.ic_stop)
                    binding.assistantSpeakButton.text = ctx.getString(
                        if (lang == AppLang.HI) R.string.assistant_stop_hi else R.string.assistant_stop_en
                    )
                } else {
                    binding.assistantSpeakButton.setIconResource(R.drawable.ic_volume_up)
                    binding.assistantSpeakButton.text = ctx.getString(
                        if (lang == AppLang.HI) R.string.assistant_listen_hi else R.string.assistant_listen_en
                    )
                }
                binding.assistantSpeakButton.setOnClickListener {
                    onToggleSpeak(item)
                }
            }
        }
    }

    companion object {
        private const val VIEW_USER = 1
        private const val VIEW_BOT = 2
    }
}
