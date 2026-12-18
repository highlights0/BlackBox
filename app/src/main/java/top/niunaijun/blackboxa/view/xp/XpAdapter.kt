package top.niunaijun.blackboxa.view.xp

import android.content.res.ColorStateList
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import cbfg.rvadapter.RVHolder
import cbfg.rvadapter.RVHolderFactory
import top.niunaijun.blackboxa.R
import top.niunaijun.blackboxa.bean.XpModuleInfo
import top.niunaijun.blackboxa.databinding.ItemXpBinding

class XpAdapter(
    private val onToggle: (XpModuleInfo, Boolean) -> Unit,
    private val onMenu: (View, XpModuleInfo) -> Unit
) : RVHolderFactory() {
    override fun createViewHolder(parent: ViewGroup?, viewType: Int, item: Any): RVHolder<out Any> {
        return XpVH(inflate(R.layout.item_xp, parent), onToggle, onMenu)
    }

    class XpVH(itemView: View, private val onToggle: (XpModuleInfo, Boolean) -> Unit,
               private val onMenu: (View, XpModuleInfo) -> Unit) : RVHolder<XpModuleInfo>(itemView) {
        private val binding = ItemXpBinding.bind(itemView)

        override fun setContent(item: XpModuleInfo, isSelected: Boolean, payload: Any?) {
            binding.icon.setImageDrawable(item.icon)
            binding.name.text = item.name
            binding.packageName.text = item.packageName
            binding.desc.text = item.desc
            binding.desc.visibility = if (item.desc.isBlank()) View.GONE else View.VISIBLE
            binding.version.text = if (item.version.startsWith("v")) item.version else "v${item.version}"
            binding.status.setText(if (item.enable) R.string.module_enabled else R.string.module_disabled)
            val color = ContextCompat.getColor(itemView.context, if (item.enable) R.color.ui_selection else R.color.ui_surface_variant)
            binding.status.backgroundTintList = ColorStateList.valueOf(color)
            // Binding/recycling must not toggle a module or terminate guest processes.
            binding.enable.setOnCheckedChangeListener(null)
            binding.enable.isChecked = item.enable
            binding.enable.contentDescription = itemView.context.getString(R.string.toggle_module, item.name)
            binding.enable.setOnCheckedChangeListener { _, enabled ->
                if (enabled != item.enable) onToggle(item, enabled)
            }
            binding.more.setOnClickListener { onMenu(it, item) }
        }
    }
}
