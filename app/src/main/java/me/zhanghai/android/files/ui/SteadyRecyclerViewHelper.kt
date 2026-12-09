/*
 * Notaria: a fast-scroll helper for the file list.
 *
 * Based on RecyclerViewHelper from AndroidFastScroll (Copyright 2019 Google LLC, Apache-2.0).
 * The stock helper estimates the scroll range from the height of the first visible row
 * including item decorations, so when that row happens to carry a date header the whole
 * scroll range changes by half and the thumb jumps. This one measures the row itself.
 */

package me.zhanghai.android.files.ui

import android.graphics.Canvas
import android.view.MotionEvent
import android.view.View
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import me.zhanghai.android.fastscroll.FastScroller
import me.zhanghai.android.fastscroll.PopupTextProvider
import me.zhanghai.android.fastscroll.Predicate
import me.zhanghai.android.files.filelist.HasHeaderMetrics
import me.zhanghai.android.files.filelist.HeaderMetrics

class SteadyRecyclerViewHelper(
    private val view: RecyclerView,
    private val popupTextProvider: PopupTextProvider?
) : FastScroller.ViewHelper {
    override fun addOnPreDrawListener(onPreDraw: Runnable) {
        view.addItemDecoration(object : RecyclerView.ItemDecoration() {
            override fun onDraw(canvas: Canvas, parent: RecyclerView, state: RecyclerView.State) {
                onPreDraw.run()
            }
        })
    }

    override fun addOnScrollChangedListener(onScrollChanged: Runnable) {
        view.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                onScrollChanged.run()
            }
        })
    }

    override fun addOnTouchEventListener(onTouchEvent: Predicate<MotionEvent>) {
        view.addOnItemTouchListener(object : RecyclerView.SimpleOnItemTouchListener() {
            override fun onInterceptTouchEvent(rv: RecyclerView, e: MotionEvent): Boolean =
                onTouchEvent.test(e)

            override fun onTouchEvent(rv: RecyclerView, e: MotionEvent) {
                onTouchEvent.test(e)
            }
        })
    }

    private fun metrics(): HeaderMetrics? = (view.adapter as? HasHeaderMetrics)?.headerMetrics

    // Top of the item at [position], headers included, measured from the start of the content.
    private fun contentTop(position: Int, itemHeight: Int, metrics: HeaderMetrics?): Long =
        position.toLong() * itemHeight +
            (metrics?.let { it.headersBefore(position).toLong() * it.headerHeightPx } ?: 0L)

    override fun getScrollRange(): Int {
        val itemCount = rowCount()
        val itemHeight = itemHeight()
        if (itemCount == 0 || itemHeight == 0) {
            return 0
        }
        val metrics = metrics()
        val headers = metrics?.let { it.totalHeaders().toLong() * it.headerHeightPx } ?: 0L
        return (view.paddingTop + itemCount.toLong() * itemHeight + headers +
            view.paddingBottom).toInt()
    }

    override fun getScrollOffset(): Int {
        val first = firstRow()
        if (first == RecyclerView.NO_POSITION) {
            return 0
        }
        val metrics = if (layoutManager() is GridLayoutManager) null else metrics()
        return (view.paddingTop + contentTop(first, itemHeight(), metrics) - firstRowTop()).toInt()
    }

    override fun scrollTo(offset: Int) {
        view.stopScroll()
        val itemHeight = itemHeight()
        val manager = layoutManager() ?: return
        if (itemHeight == 0) {
            return
        }
        val rows = rowCount()
        val isGrid = manager is GridLayoutManager
        val metrics = if (isGrid) null else metrics()
        val adjusted = offset - view.paddingTop
        // Largest row whose top is at or above the requested offset.
        var low = 0
        var high = (rows - 1).coerceAtLeast(0)
        while (low < high) {
            val mid = (low + high + 1) ushr 1
            if (contentTop(mid, itemHeight, metrics) <= adjusted) low = mid else high = mid - 1
        }
        val rowTop = (contentTop(low, itemHeight, metrics) - adjusted).toInt()
        val position = if (isGrid) low * (manager as GridLayoutManager).spanCount else low
        // LinearLayoutManager takes the offset from paddingTop, not from the view's top.
        manager.scrollToPositionWithOffset(position, rowTop - view.paddingTop)
    }

    override fun getPopupText(): CharSequence? {
        val provider = popupTextProvider ?: (view.adapter as? PopupTextProvider) ?: return null
        val position = firstAdapterPosition()
        if (position == RecyclerView.NO_POSITION) {
            return null
        }
        return provider.getPopupText(view, position)
    }

    private fun layoutManager(): LinearLayoutManager? =
        (view.layoutManager as? LinearLayoutManager)?.takeIf {
            it.orientation == RecyclerView.VERTICAL
        }

    private fun rowCount(): Int {
        val manager = layoutManager() ?: return 0
        val count = manager.itemCount
        if (count == 0) {
            return 0
        }
        return if (manager is GridLayoutManager) (count - 1) / manager.spanCount + 1 else count
    }

    // The height of the row itself, ignoring item decorations such as the date headers.
    private fun itemHeight(): Int {
        if (view.childCount == 0) {
            return 0
        }
        val child = view.getChildAt(0)
        val params = child.layoutParams as? RecyclerView.LayoutParams
        return child.height + (params?.topMargin ?: 0) + (params?.bottomMargin ?: 0)
    }

    private fun firstAdapterPosition(): Int {
        if (view.childCount == 0) {
            return RecyclerView.NO_POSITION
        }
        return layoutManager()?.getPosition(view.getChildAt(0)) ?: RecyclerView.NO_POSITION
    }

    private fun firstRow(): Int {
        val position = firstAdapterPosition()
        if (position == RecyclerView.NO_POSITION) {
            return position
        }
        val manager = layoutManager()
        return if (manager is GridLayoutManager) position / manager.spanCount else position
    }

    private fun firstRowTop(): Int {
        if (view.childCount == 0) {
            return 0
        }
        val child: View = view.getChildAt(0)
        val bounds = android.graphics.Rect()
        view.getDecoratedBoundsWithMargins(child, bounds)
        return bounds.top
    }
}
