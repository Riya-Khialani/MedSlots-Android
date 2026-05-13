package com.medslots.app.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.medslots.app.R

class ReportListAdapter(
    private val items: List<Map<String, Any?>>,
    private val onView: (Map<String, Any?>) -> Unit,
    private val onDelete: (Int) -> Unit
) : RecyclerView.Adapter<ReportListAdapter.ViewHolder>() {

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val ivFileIcon: ImageView = view.findViewById(R.id.ivFileIcon)
        val layoutFileIcon: View = view.findViewById(R.id.layoutFileIcon)
        val tvFileName: TextView = view.findViewById(R.id.tvFileName)
        val ivCloudStatus: ImageView = view.findViewById(R.id.ivCloudStatus)
        val tvUploadDate: TextView = view.findViewById(R.id.tvUploadDate)
        val tvFileSize: TextView = view.findViewById(R.id.tvFileSize)
        val btnView: ImageView = view.findViewById(R.id.btnView)
        val btnDelete: ImageView = view.findViewById(R.id.btnDelete)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_report, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = items[position]

        val fileName = (item["fileName"] ?: "Unknown file").toString()
        holder.tvFileName.text = fileName

        // File icon based on extension
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val iconRes = when (ext) {
            "pdf" -> android.R.drawable.ic_menu_agenda
            "doc", "docx" -> android.R.drawable.ic_menu_edit
            "jpg", "jpeg", "png" -> android.R.drawable.ic_menu_gallery
            else -> android.R.drawable.ic_menu_save
        }
        holder.ivFileIcon.setImageResource(iconRes)

        // Cloud status
        holder.ivCloudStatus.setImageResource(android.R.drawable.presence_online)

        // Upload date
        val timestamp = item["uploadDate"]
        holder.tvUploadDate.text = if (timestamp is com.google.firebase.Timestamp) {
            val date = timestamp.toDate()
            "Uploaded • ${date.date}/${date.month + 1}/${date.year + 1900}"
        } else "Uploaded"

        // File size
        val size = try { (item["fileSize"] ?: 0).toString().toLong() } catch (e: Exception) { 0L }
        holder.tvFileSize.text = formatFileSize(size)

        holder.btnView.setOnClickListener { onView(item) }
        holder.btnDelete.setOnClickListener { onDelete(holder.adapterPosition) }
    }

    override fun getItemCount() = items.size

    private fun formatFileSize(bytes: Long): String {
        return when {
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 -> "${bytes / 1024} KB"
            else -> "${"%.1f".format(bytes / (1024.0 * 1024.0))} MB"
        }
    }
}
