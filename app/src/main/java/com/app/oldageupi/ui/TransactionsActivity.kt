package com.app.oldageupi.ui

import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.recyclerview.widget.LinearLayoutManager
import com.app.oldageupi.R
import com.app.oldageupi.data.AppLang
import com.app.oldageupi.databinding.ActivityTransactionsBinding

class TransactionsActivity : BaseActivity() {

    private lateinit var binding: ActivityTransactionsBinding
    private lateinit var adapter: TransactionAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityTransactionsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applySafeInsets(binding.main)

        binding.btnBack.setOnClickListener { finish() }

        val isHindi = repo.getLang() == AppLang.HI
        binding.tvTxnsHeader.text = getString(if (isHindi) R.string.transactions_hi else R.string.transactions_en)
        binding.tvEmptyTransactions.text = getString(
            if (isHindi) R.string.no_transactions_hi else R.string.no_transactions_en
        )

        adapter = TransactionAdapter()
        binding.transactionsList.layoutManager = LinearLayoutManager(this)
        binding.transactionsList.adapter = adapter

        binding.swipeRefresh.setColorSchemeResources(R.color.brandPrimary)
        binding.swipeRefresh.setOnRefreshListener {
            loadTransactions()
            binding.swipeRefresh.isRefreshing = false
        }

        loadTransactions()
    }

    private fun loadTransactions() {
        val list = repo.getTransactions(repo.getPhone())
        adapter.submitList(list)
        binding.tvEmptyTransactions.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
        binding.transactionsList.visibility = if (list.isEmpty()) View.GONE else View.VISIBLE
    }
}
