package com.example.strukpintar.ui

import android.graphics.Canvas
import androidx.core.graphics.drawable.toDrawable
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.graphics.drawable.DrawableCompat
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import com.example.strukpintar.R

/** Geser kiri/kanan untuk menghapus; latar merah + ikon tempat sampah tergambar saat digeser. */
class SwipeToDeleteCallback(
    private val onItemSwiped: (position: Int) -> Unit
) : ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT) {

    override fun onMove(
        recyclerView: RecyclerView,
        viewHolder: RecyclerView.ViewHolder,
        target: RecyclerView.ViewHolder
    ) = false

    override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
        onItemSwiped(viewHolder.bindingAdapterPosition)
    }

    override fun onChildDraw(
        c: Canvas, recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder,
        dX: Float, dY: Float, actionState: Int, isCurrentlyActive: Boolean
    ) {
        val item = viewHolder.itemView
        val context = recyclerView.context
        if (dX != 0f) {
            val background = context.getColor(R.color.swipe_delete_bg).toDrawable()
            if (dX > 0) background.setBounds(item.left, item.top, item.left + dX.toInt(), item.bottom)
            else background.setBounds(item.right + dX.toInt(), item.top, item.right, item.bottom)
            background.draw(c)

            AppCompatResources.getDrawable(context, R.drawable.ic_delete)?.let { icon ->
                val wrapped = DrawableCompat.wrap(icon.mutate())
                DrawableCompat.setTint(wrapped, context.getColor(R.color.white))
                val margin = (item.height - icon.intrinsicHeight) / 2
                val top = item.top + margin
                val bottom = top + icon.intrinsicHeight
                if (dX > 0 && dX > margin + icon.intrinsicWidth) {
                    wrapped.setBounds(item.left + margin, top, item.left + margin + icon.intrinsicWidth, bottom)
                    wrapped.draw(c)
                } else if (dX < 0 && -dX > margin + icon.intrinsicWidth) {
                    wrapped.setBounds(item.right - margin - icon.intrinsicWidth, top, item.right - margin, bottom)
                    wrapped.draw(c)
                }
            }
        }
        super.onChildDraw(c, recyclerView, viewHolder, dX, dY, actionState, isCurrentlyActive)
    }
}
