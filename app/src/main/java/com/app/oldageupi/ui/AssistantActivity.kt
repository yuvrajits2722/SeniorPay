package com.app.oldageupi.ui

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.LinearLayout
import androidx.activity.enableEdgeToEdge
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.app.oldageupi.R
import com.app.oldageupi.data.AppLang
import com.app.oldageupi.data.AssistantEngine
import com.app.oldageupi.data.ChatRole
import com.app.oldageupi.databinding.ActivityAssistantBinding
import com.app.oldageupi.util.VoiceHelper
import com.google.android.material.button.MaterialButton
import java.util.UUID

class AssistantActivity : BaseActivity() {

    private lateinit var binding: ActivityAssistantBinding
    private lateinit var adapter: AssistantAdapter
    private var voiceHelper: VoiceHelper? = null

    private val streamHandler = Handler(Looper.getMainLooper())
    private var isBusy = false
    private var activeSpeakingId: String? = null
    private lateinit var lang: AppLang

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityAssistantBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applySafeInsets(binding.main, includeIme = true)

        voiceHelper = VoiceHelper(this)
        lang = repo.getLang()

        setupHeaderAndLocalizedCopy()
        setupRecycler()
        setupSuggestions()
        setupInputBar()
        loadHistory()
    }

    private fun setupHeaderAndLocalizedCopy() {
        val isHi = lang == AppLang.HI
        binding.tvAssistantHeader.text = getString(if (isHi) R.string.assistant_title_hi else R.string.assistant_title_en)
        binding.tvEmptyTitle.text = getString(if (isHi) R.string.assistant_empty_title_hi else R.string.assistant_empty_title_en)
        binding.tvEmptySub.text = getString(if (isHi) R.string.assistant_empty_sub_hi else R.string.assistant_empty_sub_en)
        binding.tvThinkingLabel.text = getString(if (isHi) R.string.assistant_thinking_hi else R.string.assistant_thinking_en)
        binding.assistantInput.hint = getString(if (isHi) R.string.assistant_input_hint_hi else R.string.assistant_input_hint_en)

        binding.assistantBackButton.setOnClickListener { finish() }
        binding.assistantClearButton.setOnClickListener {
            clearChat()
        }
    }

    private fun setupRecycler() {
        adapter = AssistantAdapter(lang) { item ->
            toggleSpeakItem(item)
        }
        binding.assistantMessagesList.layoutManager = LinearLayoutManager(this).apply {
            stackFromEnd = true
        }
        binding.assistantMessagesList.adapter = adapter
    }

    private fun setupSuggestions() {
        val suggestions = if (lang == AppLang.HI) {
            listOf(
                "स्कैन करके कैसे भुगतान करूँ?",
                "मेरा बैलेंस कितना है?",
                "इस महीने कितना खर्च हुआ?",
                "CR और DR क्या है?"
            )
        } else {
            listOf(
                "How do I scan and pay?",
                "What is my balance?",
                "How much did I spend this month?",
                "What is CR and DR?"
            )
        }

        binding.suggestionsRow.removeAllViews()
        val marginEndPx = (10 * resources.displayMetrics.density).toInt()
        val minHeightPx = (48 * resources.displayMetrics.density).toInt()

        suggestions.forEach { text ->
            val chipBtn = MaterialButton(
                this,
                null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle
            ).apply {
                this.text = text
                textSize = 16f
                isAllCaps = false
                minHeight = minHeightPx
                setTextColor(ContextCompat.getColor(this@AssistantActivity, R.color.brandPrimary))
                setBackgroundColor(ContextCompat.getColor(this@AssistantActivity, R.color.brandSecondary))
                strokeColor = ContextCompat.getColorStateList(this@AssistantActivity, R.color.brandPrimary)
                strokeWidth = (2 * resources.displayMetrics.density).toInt()
                cornerRadius = (24 * resources.displayMetrics.density).toInt()
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    marginEnd = marginEndPx
                }
                setOnClickListener {
                    if (!isBusy) {
                        sendQuestion(text)
                    }
                }
            }
            binding.suggestionsRow.addView(chipBtn)
        }
    }

    private fun setupInputBar() {
        attachPressScale(binding.assistantSendButton)

        binding.assistantInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                updateSendButtonState()
            }
        })

        binding.assistantSendButton.setOnClickListener {
            val question = binding.assistantInput.text?.toString().orEmpty().trim()
            if (question.isNotBlank() && !isBusy) {
                binding.assistantInput.setText("")
                sendQuestion(question)
            }
        }
        updateSendButtonState()
    }

    private fun updateSendButtonState() {
        val hasText = !binding.assistantInput.text?.toString().isNullOrBlank()
        val enabled = hasText && !isBusy
        binding.assistantSendButton.isEnabled = enabled
        binding.assistantSendButton.alpha = if (enabled) 1.0f else 0.4f
    }

    private fun loadHistory() {
        val phone = repo.getPhone()
        val history = repo.getAssistantHistory(phone).map {
            UiChatItem(id = it.id, role = it.role, content = it.content, isStreaming = false)
        }
        adapter.submitMessages(history)
        updateEmptyState(history.isEmpty())
        scrollToBottom()
    }

    private fun updateEmptyState(isEmpty: Boolean) {
        binding.assistantEmptyState.visibility = if (isEmpty) View.VISIBLE else View.GONE
        binding.assistantMessagesList.visibility = if (isEmpty) View.GONE else View.VISIBLE
    }

    private fun sendQuestion(rawQuestion: String) {
        val phone = repo.getPhone()
        val user = repo.getCurrentUser()
        if (user == null) {
            showError("User profile not found.")
            return
        }

        binding.assistantError.errorBannerRoot.visibility = View.GONE
        stopAnySpeech()

        isBusy = true
        updateSendButtonState()
        updateEmptyState(false)

        val tempUserId = "tmp_u_${UUID.randomUUID()}"
        val tempBotId = "tmp_b_${UUID.randomUUID()}"

        adapter.addItem(UiChatItem(id = tempUserId, role = ChatRole.USER, content = rawQuestion))
        scrollToBottom()

        binding.assistantThinking.visibility = View.VISIBLE

        val txns = repo.getTransactions(phone).take(15)
        val (monthlyCr, monthlyDr) = repo.getMonthlyTotals(phone)
        val fullReply = AssistantEngine.generateReply(
            rawMessage = rawQuestion,
            lang = lang,
            user = user,
            monthlyCr = monthlyCr,
            monthlyDr = monthlyDr,
            recentTxns = txns
        )

        // Stream word-by-word like SSE deltas
        val words = fullReply.split(" ")
        streamHandler.postDelayed({
            if (isFinishing || isDestroyed) return@postDelayed
            binding.assistantThinking.visibility = View.GONE
            adapter.addItem(UiChatItem(id = tempBotId, role = ChatRole.ASSISTANT, content = "", isStreaming = true))
            streamWordChunk(
                words = words,
                wordIndex = 0,
                accumulated = StringBuilder(),
                phone = phone,
                rawQuestion = rawQuestion,
                fullReply = fullReply
            )
        }, 350L)
    }

    private fun streamWordChunk(
        words: List<String>,
        wordIndex: Int,
        accumulated: StringBuilder,
        phone: String,
        rawQuestion: String,
        fullReply: String
    ) {
        if (isFinishing || isDestroyed) return

        val chunkEnd = (wordIndex + 3).coerceAtMost(words.size)
        for (i in wordIndex until chunkEnd) {
            if (accumulated.isNotEmpty()) accumulated.append(" ")
            accumulated.append(words[i])
        }

        val finished = chunkEnd >= words.size
        if (!finished) {
            adapter.updateLastAssistantItem(accumulated.toString(), isStreaming = true)
            scrollToBottom()
            streamHandler.postDelayed({
                streamWordChunk(words, chunkEnd, accumulated, phone, rawQuestion, fullReply)
            }, 55L)
        } else {
            val (_, savedBot) = repo.saveAssistantExchange(phone, rawQuestion, fullReply)
            adapter.updateLastAssistantItem(fullReply, isStreaming = false, finalId = savedBot.id)
            scrollToBottom()
            isBusy = false
            updateSendButtonState()

            if (repo.isVoiceEnabled()) {
                playAssistantMessage(savedBot.id, fullReply)
            }
        }
    }

    private fun toggleSpeakItem(item: UiChatItem) {
        if (activeSpeakingId == item.id) {
            stopAnySpeech()
        } else {
            playAssistantMessage(item.id, item.content)
        }
    }

    private fun playAssistantMessage(id: String, text: String) {
        activeSpeakingId = id
        adapter.setActiveSpeakingId(id)
        voiceHelper?.speak(text, lang, true) {
            if (activeSpeakingId == id) {
                activeSpeakingId = null
                adapter.setActiveSpeakingId(null)
            }
        }
    }

    private fun stopAnySpeech() {
        voiceHelper?.stopSpeaking()
        if (activeSpeakingId != null) {
            activeSpeakingId = null
            adapter.setActiveSpeakingId(null)
        }
    }

    private fun clearChat() {
        if (isBusy) return
        try {
            stopAnySpeech()
            repo.clearAssistantHistory(repo.getPhone())
            adapter.submitMessages(emptyList())
            updateEmptyState(true)
            binding.assistantError.errorBannerRoot.visibility = View.GONE
        } catch (_: Exception) {
            showError(getString(R.string.assistant_clear_error))
        }
    }

    private fun showError(message: String) {
        binding.assistantError.tvErrorBannerMessage.text = message
        binding.assistantError.errorBannerRoot.visibility = View.VISIBLE
    }

    private fun scrollToBottom() {
        val count = adapter.itemCount
        if (count > 0) {
            binding.assistantMessagesList.post {
                binding.assistantMessagesList.smoothScrollToPosition(count - 1)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        streamHandler.removeCallbacksAndMessages(null)
        voiceHelper?.shutdown()
        voiceHelper = null
    }
}
