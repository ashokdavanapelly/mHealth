package com.example.mhealth

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class HistoryAdapter(private val recordList: List<HistoryRecord>) : 
    RecyclerView.Adapter<HistoryAdapter.HistoryViewHolder>() {

    class HistoryViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val ivIcon: ImageView = itemView.findViewById(R.id.iv_record_icon)
        val tvTime: TextView = itemView.findViewById(R.id.tv_record_time)
        val tvValue: TextView = itemView.findViewById(R.id.tv_record_value)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HistoryViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_history_record, parent, false)
        return HistoryViewHolder(view)
    }

    override fun onBindViewHolder(holder: HistoryViewHolder, position: Int) {
        val currentRecord = recordList[position]

        // 1. Set the Text
        holder.tvTime.text = currentRecord.time
        holder.tvValue.text = currentRecord.value

        // 2. Change the Icon dynamically based on the type of record to match Dashboard
        when (currentRecord.type) {
            RecordType.HEART_RATE -> {
                holder.ivIcon.setImageResource(R.drawable.logo_final)
                holder.ivIcon.imageTintList = null // Use original colors
            }
            RecordType.STEPS -> {
                holder.ivIcon.setImageResource(R.drawable.ic_steps_image)
                holder.ivIcon.imageTintList = null
            }
            RecordType.SPO2 -> {
                holder.ivIcon.setImageResource(R.drawable.ic_spo2_image)
                holder.ivIcon.imageTintList = null
            }
        }
    }

    override fun getItemCount(): Int {
        return recordList.size
    }
}