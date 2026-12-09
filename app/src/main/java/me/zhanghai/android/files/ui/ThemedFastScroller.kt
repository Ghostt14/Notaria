/*
 * Copyright (c) 2019 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.ui

import android.view.ViewGroup
import me.zhanghai.android.fastscroll.FastScroller
import me.zhanghai.android.fastscroll.FastScrollerBuilder

object ThemedFastScroller {
    fun create(view: ViewGroup): FastScroller = FastScrollerBuilder(view).useMd2Style().also {
            // Notaria: steadier thumb with the date headers (see SteadyRecyclerViewHelper).
            if (view is androidx.recyclerview.widget.RecyclerView) {
                it.setViewHelper(SteadyRecyclerViewHelper(view, null))
            }
        }.build()
}
