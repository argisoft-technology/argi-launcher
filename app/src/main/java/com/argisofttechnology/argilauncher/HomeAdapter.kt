package com.argisofttechnology.argilauncher

import android.content.Context
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView

/** Lo que puede haber en una pagina del inicio: una aplicacion o un boton de navegacion. */
sealed class HomeItem {
    class App(val entry: AppEntry) : HomeItem()
    class Nav(val pageIndex: Int, val label: String, val isNext: Boolean) : HomeItem()
}

class HomeAdapter(
    private val context: Context,
    private val palette: Palette,
    private val columns: Int,
    private val onOpenApp: (AppEntry, Int) -> Unit,
    private val onLongApp: (AppEntry) -> Unit,
    private val onActionApp: (AppEntry, Int) -> Unit,
    private val onOpenPage: (Int) -> Unit,
    private val onRemoveStep: (Int) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private val items = ArrayList<HomeItem>()

    fun submit(list: List<HomeItem>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = items.size

    override fun getItemViewType(position: Int): Int =
        if (items[position] is HomeItem.Nav) TYPE_NAV else TYPE_APP

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val margin = parent.context.dp(4f)
        return if (viewType == TYPE_NAV) {
            val view = NavTileView(parent.context)
            view.layoutParams = RecyclerView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(margin, margin, margin, margin) }
            NavHolder(view)
        } else {
            val view = HomeTileView(parent.context)
            view.layoutParams = RecyclerView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(margin, margin, margin, margin) }
            AppHolder(view)
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = items[position]) {
            is HomeItem.App -> {
                val tile = (holder as AppHolder).tile
                tile.bind(
                    entry = item.entry,
                    position = position,
                    columns = columns,
                    palette = palette,
                    onOpen = {
                        val current = holder.bindingAdapterPosition
                        onOpenApp(item.entry, if (current >= 0) current else position)
                    },
                    onLong = { onLongApp(item.entry) },
                    onAction = { action -> onActionApp(item.entry, action) }
                )
            }
            is HomeItem.Nav -> {
                val tile = (holder as NavHolder).tile
                tile.bind(
                    label = item.label,
                    position = position,
                    columns = columns,
                    palette = palette,
                    onOpen = { onOpenPage(item.pageIndex) },
                    onRemoveStep = if (item.isNext) ({ onRemoveStep(item.pageIndex - 1) }) else null
                )
            }
        }
    }

    class AppHolder(val tile: HomeTileView) : RecyclerView.ViewHolder(tile)
    class NavHolder(val tile: NavTileView) : RecyclerView.ViewHolder(tile)

    companion object {
        private const val TYPE_APP = 0
        private const val TYPE_NAV = 1
    }
}
