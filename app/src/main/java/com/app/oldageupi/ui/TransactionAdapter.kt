package com.app.oldageupi.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.app.oldageupi.R
import com.app.oldageupi.data.TransactionRecord
import com.app.oldageupi.data.TransactionType
import com.app.oldageupi.data.UpiValidator
import com.app.oldageupi.databinding.ItemTransactionRowBinding

class TransactionAdapter : RecyclerView.Adapter<TransactionAdapter.ViewHolder>() {

    private val items = mutableListOf<TransactionRecord>()

    fun submitList(list: List<TransactionRecord>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemTransactionRowBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    class ViewHolder(private val binding: ItemTransactionRowBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(txn: TransactionRecord) {
            val ctx = binding.root.context
            binding.tvTxnParty.text = txn.party
            binding.tvTxnDate.text = UpiValidator.formatIndianDateTime(txn.createdAtMillis)

            val formatted = UpiValidator.formatIndianRupees(txn.amountRupees)
            if (txn.type == TransactionType.CR) {
                binding.tvTxnBadge.text = "CR"
                binding.tvTxnBadge.setBackgroundResource(R.drawable.bg_circle_green)
                binding.tvTxnAmount.text = "+$formatted"
                binding.tvTxnAmount.setTextColor(ContextCompat.getColor(ctx, R.color.success))
            } else {
                binding.tvTxnBadge.text = "DR"
                binding.tvTxnBadge.setBackgroundResource(R.drawable.bg_circle_red)
                binding.tvTxnAmount.text = "-$formatted"
                binding.tvTxnAmount.setTextColor(ContextCompat.getColor(ctx, R.color.error))
            }
        }
    }
}
