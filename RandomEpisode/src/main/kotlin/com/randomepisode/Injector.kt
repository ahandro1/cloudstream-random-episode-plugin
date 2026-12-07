package com.randomepisode

import android.content.Context
import android.text.TextUtils
import android.util.Log
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.widget.NestedScrollView
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.lagradost.cloudstream3.ui.result.LinearListLayout
import com.lagradost.cloudstream3.ui.result.ResultFragmentPhone
import com.lagradost.cloudstream3.ui.result.ResultFragmentTv
import com.lagradost.cloudstream3.ui.result.ResultViewModel2
import com.lagradost.cloudstream3.widget.FlowLayout
import com.randomepisode.RandomPicker.Scope

/**
 * Adds the two Random buttons to CloudStream's show page.
 *
 * Phone: a row of two chip buttons above the Season / Sort row, styled like those chips.
 * TV, action row: two round buttons right after Resume, styled like the others in that row.
 * TV, episodes panel: two items under the season list, inflated from the app's own season item.
 *
 * Every entry point is wrapped in try/catch: if CloudStream changes its layout, the buttons just
 * don't appear.
 */
object Injector {
    private const val TAG = "RandomEpisode"

    // Tags mark what we added, so a plugin reload or a second callback never adds a second copy.
    private const val TAG_PHONE_ROW = "random_episode_phone_row"
    private const val TAG_TV_ROW_ITEM = "random_episode_tv_row_item"
    private const val TAG_TV_PANEL_COLUMN = "random_episode_tv_panel_column"

    private const val LABEL_SEASON = "Random (this season)"
    private const val LABEL_ALL = "Random (all)"
    private const val ICON = "shuffle_24px"

    fun onResultView(fragment: Fragment, root: View) {
        try {
            when (fragment) {
                is ResultFragmentTv -> {
                    val vm = ViewModelProvider(fragment)[ResultViewModel2::class.java]
                    when (Settings.tvPlacement(root.context)) {
                        Settings.TvPlacement.ACTION_ROW -> injectTvRow(fragment, root, vm)
                        Settings.TvPlacement.EPISODES_PANEL -> injectTvPanel(fragment, root, vm)
                    }
                }

                is ResultFragmentPhone -> {
                    val vm = ViewModelProvider(fragment)[ResultViewModel2::class.java]
                    injectPhone(fragment, root, vm)
                }
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Adding Random buttons failed", t)
        }
    }

    /** A show has something to randomize once it has 2+ episodes; movies have at most 1. */
    private fun isSeries(vm: ResultViewModel2): Boolean = RandomPicker.allEpisodes(vm).size >= 2

    /** Re-runs [update] whenever the page's episodes, seasons or ranges change. */
    private fun observePage(fragment: Fragment, vm: ResultViewModel2, update: () -> Unit) {
        val owner = fragment.viewLifecycleOwner
        val safeUpdate = {
            try {
                update()
            } catch (t: Throwable) {
                Log.e(TAG, "Updating Random buttons failed", t)
            }
        }
        vm.episodes.observe(owner) { safeUpdate() }
        vm.seasonSelections.observe(owner) { safeUpdate() }
        vm.rangeSelections.observe(owner) { safeUpdate() }
    }

    // ===== Phone =====

    private fun injectPhone(fragment: Fragment, root: View, vm: ResultViewModel2) {
        val ctx = root.context
        val seasonButton = root.findAppView<MaterialButton>("result_season_button") ?: return
        val chipRow = seasonButton.parent as? ViewGroup ?: return
        val column = chipRow.parent as? ViewGroup ?: return
        if (column.findViewWithTag<View>(TAG_PHONE_ROW) != null) return

        val row = FlowLayout(ctx).apply {
            tag = TAG_PHONE_ROW
            itemSpacing = ctx.dp(10)
            visibility = View.GONE
        }
        val height = seasonButton.layoutParams?.height?.takeIf { it > 0 } ?: ctx.dp(40)
        listOf(LABEL_SEASON to Scope.SEASON, LABEL_ALL to Scope.ALL).forEach { (label, scope) ->
            val button = phoneButton(ctx, seasonButton, label) { RandomPicker.play(ctx, vm, scope) }
            row.addView(button, ViewGroup.MarginLayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, height))
        }
        column.addView(
            row,
            column.indexOfChild(chipRow),
            ViewGroup.MarginLayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = ctx.dp(10) }
        )

        observePage(fragment, vm) {
            row.visibility = if (isSeries(vm)) View.VISIBLE else View.GONE
        }
    }

    /** A chip button that copies the look of the Season / Sort chips. */
    private fun phoneButton(ctx: Context, style: MaterialButton, label: String, onClick: () -> Unit) =
        MaterialButton(ctx).apply {
            id = View.generateViewId()
            text = label
            isAllCaps = false
            maxLines = 1
            backgroundTintList = style.backgroundTintList
            strokeColor = style.strokeColor
            strokeWidth = style.strokeWidth
            rippleColor = style.rippleColor
            // Throws if the source button has a custom background; the default shape is fine then.
            runCatching { shapeAppearanceModel = style.shapeAppearanceModel }
            setTextColor(style.textColors)
            setTextSize(TypedValue.COMPLEX_UNIT_PX, style.textSize)
            typeface = style.typeface
            insetTop = style.insetTop
            insetBottom = style.insetBottom
            icon = AppRes.drawable(ctx, ICON)
            iconTint = style.iconTint
            iconSize = ctx.dp(18)
            iconPadding = ctx.dp(6)
            iconGravity = MaterialButton.ICON_GRAVITY_TEXT_START
            setPadding(ctx.dp(12), style.paddingTop, ctx.dp(12), style.paddingBottom)
            setOnClickListener { onClick() }
        }

    // ===== TV: action row =====

    private fun injectTvRow(fragment: Fragment, root: View, vm: ResultViewModel2) {
        val ctx = root.context
        val resumeItem = root.findAppView<LinearLayout>("result_resume_series") ?: return
        val styleButton = root.findAppView<MaterialButton>("result_resume_series_button") ?: return
        val styleText = root.findAppView<TextView>("result_resume_series_text") ?: return
        val row = resumeItem.parent as? ViewGroup ?: return
        if (row.findViewWithTag<View>(TAG_TV_ROW_ITEM) != null) return
        val scroll = root.findAppView<NestedScrollView>("result_finish_loading")

        val items = listOf(LABEL_SEASON to Scope.SEASON, LABEL_ALL to Scope.ALL).map { (label, scope) ->
            tvRowItem(ctx, resumeItem, styleButton, styleText, label, scroll) {
                RandomPicker.play(ctx, vm, scope)
            }
        }
        var index = row.indexOfChild(resumeItem) + 1
        for (item in items) row.addView(item, index++)

        observePage(fragment, vm) {
            val show = isSeries(vm)
            for (item in items) item.visibility = if (show) View.VISIBLE else View.GONE
        }
    }

    /** One round icon button with a scrolling label under it, like Resume / Bookmark. */
    private fun tvRowItem(
        ctx: Context,
        styleItem: LinearLayout,
        styleButton: MaterialButton,
        styleText: TextView,
        label: String,
        scroll: NestedScrollView?,
        onClick: () -> Unit,
    ): View {
        val item = LinearLayout(ctx).apply {
            tag = TAG_TV_ROW_ITEM
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            layoutParams = (styleItem.layoutParams as? LinearLayout.LayoutParams)
                ?.let { LinearLayout.LayoutParams(it) }
                ?: LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        val labelView = TextView(ctx).apply {
            this.text = label
            setTextColor(styleText.textColors)
            setTextSize(TypedValue.COMPLEX_UNIT_PX, styleText.textSize)
            typeface = styleText.typeface
            gravity = styleText.gravity
            setSingleLine(true)
            setHorizontallyScrolling(true)
            ellipsize = TextUtils.TruncateAt.MARQUEE
            marqueeRepeatLimit = -1
        }

        val button = MaterialButton(ctx).apply {
            id = View.generateViewId()
            contentDescription = label
            // ResultSmallButtonTV sets a focus-aware background drawable instead of a tint.
            val bg = AppRes.drawable(ctx, "player_button_tv_attr")
                ?: styleButton.background?.constantState?.newDrawable(ctx.resources)?.mutate()
            if (bg != null) background = bg
            backgroundTintList = null
            stateListAnimator = null
            strokeWidth = 0
            rippleColor = styleButton.rippleColor
            icon = AppRes.drawable(ctx, ICON)
            iconTint = styleButton.iconTint
            iconSize = styleButton.iconSize
            iconPadding = styleButton.iconPadding
            iconGravity = styleButton.iconGravity
            insetTop = styleButton.insetTop
            insetBottom = styleButton.insetBottom
            minWidth = styleButton.minWidth
            minimumWidth = styleButton.minimumWidth
            minHeight = styleButton.minHeight
            minimumHeight = styleButton.minimumHeight
            gravity = styleButton.gravity
            setPadding(
                styleButton.paddingLeft, styleButton.paddingTop,
                styleButton.paddingRight, styleButton.paddingBottom
            )
            tag = styleButton.tag
            isFocusable = true
            // Same remote behavior as the row's own buttons: up stays put, down goes to the description.
            nextFocusUpId = id
            nextFocusDownId = styleButton.nextFocusDownId
            setOnFocusChangeListener { _, hasFocus ->
                labelView.isSelected = hasFocus // starts the marquee on the label
                if (hasFocus) scroll?.scrollTo(0, 0)
            }
            setOnClickListener { onClick() }
        }

        val buttonParams = (styleButton.layoutParams as? LinearLayout.LayoutParams)
            ?.let { LinearLayout.LayoutParams(it) }
            ?: LinearLayout.LayoutParams(ctx.dp(60), ctx.dp(40))
        val textParams = (styleText.layoutParams as? LinearLayout.LayoutParams)
            ?.let { LinearLayout.LayoutParams(it) }
            ?: LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        item.addView(button, buttonParams)
        item.addView(labelView, textParams)
        return item
    }

    // ===== TV: episodes panel =====

    private fun injectTvPanel(fragment: Fragment, root: View, vm: ResultViewModel2) {
        val ctx = root.context
        val seasons = root.findAppView<RecyclerView>("result_season_selection") ?: return
        val holder = seasons.parent as? ViewGroup ?: return
        if ((holder.tag as? String) == TAG_TV_PANEL_COLUMN) return // already wrapped
        val itemLayout = AppRes.id(ctx, "result_selection", "layout")
        if (itemLayout == 0) return

        // Put the season list and our two items in one vertical column, in the season list's place.
        val column = LinearLayout(ctx).apply {
            tag = TAG_TV_PANEL_COLUMN
            orientation = LinearLayout.VERTICAL
            id = View.generateViewId()
        }
        val index = holder.indexOfChild(seasons)
        val seasonParams = seasons.layoutParams
        holder.removeView(seasons)
        // Weight 1 lets a long season list shrink so the buttons under it stay on screen.
        column.addView(
            seasons,
            LinearLayout.LayoutParams(
                seasonParams?.width ?: ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
            )
        )

        val inflater = LayoutInflater.from(ctx)
        val buttons = listOf(LABEL_SEASON to Scope.SEASON, LABEL_ALL to Scope.ALL).map { (label, scope) ->
            val view = inflater.inflate(itemLayout, column, false)
            view.id = View.generateViewId()
            (view as? TextView)?.text = label
            (view as? MaterialButton)?.apply {
                icon = AppRes.drawable(ctx, ICON)
                iconGravity = MaterialButton.ICON_GRAVITY_TEXT_START
                iconSize = ctx.dp(18)
                iconPadding = ctx.dp(6)
            }
            view.isFocusable = true
            view.visibility = View.GONE
            view.setOnClickListener { RandomPicker.play(ctx, vm, scope) }
            column.addView(view)
            view
        }
        holder.addView(
            column,
            index,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )

        val seasonButton = buttons[0]
        val allButton = buttons[1]
        val dub = root.findAppView<RecyclerView>("result_dub_selection")
        val range = root.findAppView<RecyclerView>("result_range_selection")
        val episodes = root.findAppView<RecyclerView>("result_episodes")
        val showButton = root.findAppView<View>("result_episodes_show_button")

        observePage(fragment, vm) {
            val show = isSeries(vm)
            for (b in buttons) b.visibility = if (show) View.VISIBLE else View.GONE
            if (show) wirePanelFocus(seasons, seasonButton, allButton, dub, range, episodes, showButton)
        }
    }

    /**
     * The Episodes panel steers the remote with explicit "next focus" ids between its columns
     * (dub | season | range | episodes), and the season list keeps focus when you press down past
     * its end. Point those links at our two items so the remote can reach them, skipping any
     * column the app has hidden. Called again whenever the page changes, since columns hide and
     * show as data loads.
     */
    private fun wirePanelFocus(
        seasons: RecyclerView,
        seasonButton: View,
        allButton: View,
        dub: RecyclerView?,
        range: RecyclerView?,
        episodes: RecyclerView?,
        showButton: View?,
    ) {
        val seasonsShown = seasons.visibility == View.VISIBLE
        val dubShown = dub?.visibility == View.VISIBLE
        val rangeShown = range?.visibility == View.VISIBLE

        // Up and down inside our column.
        seasonButton.nextFocusUpId = if (seasonsShown) seasons.id else seasonButton.id
        seasonButton.nextFocusDownId = allButton.id
        allButton.nextFocusUpId = seasonButton.id
        allButton.nextFocusDownId = allButton.id
        (seasons.layoutManager as? LinearListLayout)?.nextFocusDown = seasonButton.id

        // Left and right out of our column.
        val leftId = when {
            dubShown -> dub!!.id
            showButton != null -> showButton.id
            else -> View.NO_ID
        }
        val rightId = when {
            rangeShown -> range!!.id
            episodes != null -> episodes.id
            else -> View.NO_ID
        }
        for (b in listOf(seasonButton, allButton)) {
            b.nextFocusLeftId = leftId
            b.nextFocusRightId = rightId
        }

        // Neighbors pointing into this column land on the season list if it's shown, otherwise on us.
        val intoColumn = if (seasonsShown) seasons.id else seasonButton.id
        if (dubShown) (dub!!.layoutManager as? LinearListLayout)?.nextFocusRight = intoColumn
        if (rangeShown) {
            (range!!.layoutManager as? LinearListLayout)?.nextFocusLeft = intoColumn
        } else {
            (episodes?.layoutManager as? LinearListLayout)?.nextFocusLeft = intoColumn
        }
    }
}
