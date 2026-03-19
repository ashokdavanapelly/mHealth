package com.example.mhealth

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class AlertAdapter(private val alertList: List<Alert>) : RecyclerView.Adapter<AlertAdapter.AlertViewHolder>() {

    class AlertViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val title: TextView = itemView.findViewById(R.id.tv_alert_title)
        val message: TextView = itemView.findViewById(R.id.tv_alert_message)
        val time: TextView = itemView.findViewById(R.id.tv_alert_time)
        val iconContainer: FrameLayout = itemView.findViewById(R.id.fl_icon_container)
        val icon: ImageView = itemView.findViewById(R.id.iv_alert_icon)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AlertViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_alert_card, parent, false)
        return AlertViewHolder(view)
    }

    override fun onBindViewHolder(holder: AlertViewHolder, position: Int) {
        val alert = alertList[position]

        // Set the standard text
        holder.title.text = alert.title
        holder.message.text = alert.message
        holder.time.text = alert.timeAgo

        // Dynamically change colors and icons based on the Alert Type
        when (alert.type) {
            AlertType.FALL_DETECTED -> {
                holder.iconContainer.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#9F2020")) // Dark Red
                holder.title.setTextColor(Color.parseColor("#7A1515"))
                holder.icon.setImageResource(R.drawable.ic_fall_image)
            }
            AlertType.STEP_GOAL -> {
                holder.iconContainer.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#4178D4")) // Blue
                holder.title.setTextColor(Color.parseColor("#265299"))
                holder.icon.setImageResource(R.drawable.ic_steps_image)
            }
            AlertType.ABNORMAL_HR -> {
                holder.iconContainer.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#F29C38")) // Orange
                holder.title.setTextColor(Color.parseColor("#C4741B"))
                holder.icon.setImageResource(R.drawable.ic_spo2_image)
            }
            AlertType.SEDENTARY_ALERT -> {
                holder.iconContainer.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#607D8B")) // Blue Grey
                holder.title.setTextColor(Color.parseColor("#455A64"))
                holder.icon.setImageResource(R.drawable.ic_activity_image)
            }
        }
        
        // Ensure the icon itself is tinted white so it pops against the colored background
        holder.icon.setColorFilter(Color.WHITE)
    }

    override fun getItemCount(): Int {
        return alertList.size
    }
}
