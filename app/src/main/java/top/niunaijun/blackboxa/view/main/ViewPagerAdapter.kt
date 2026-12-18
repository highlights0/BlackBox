package top.niunaijun.blackboxa.view.main

import androidx.fragment.app.Fragment
import androidx.viewpager2.adapter.FragmentStateAdapter
import top.niunaijun.blackboxa.view.apps.AppsFragment

/** Stable IDs keep a space attached to its actual user ID, not its page position. */
class ViewPagerAdapter(fragment: Fragment) : FragmentStateAdapter(fragment) {
    private var userIds = emptyList<Int>()

    fun replaceData(ids: List<Int>) {
        if (userIds == ids) return
        userIds = ids.toList()
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = userIds.size
    override fun createFragment(position: Int): Fragment = AppsFragment.newInstance(userIds[position])
    override fun getItemId(position: Int): Long = userIds[position].toLong()
    override fun containsItem(itemId: Long): Boolean = userIds.any { it.toLong() == itemId }
}
