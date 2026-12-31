package com.argisofttechnology.argilauncher

import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView

class AppListAdapter(
    private val palette: Palette,
    private val stateFor: ((AppEntry) -> String?)? = null,
    private val onOpen: (AppEntry) -> Unit
) : RecyclerView.Adapter<AppListAdapter.RowHolder>() {

    private val items = ArrayList<AppEntry>()

    fun submit(list: List<AppEntry>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RowHolder {
        val row = AppRowView(parent.context)
        val margin = parent.context.dp(4f)
        row.layoutParams = RecyclerView.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(margin, margin, margin, margin) }
        return RowHolder(row)
    }

    override fun onBindViewHolder(holder: RowHolder, position: Int) {
        val entry = items[position]
        holder.row.bind(entry, palette, stateFor?.invoke(entry)) { onOpen(entry) }
    }

    class RowHolder(val row: AppRowView) : RecyclerView.ViewHolder(row)
}
