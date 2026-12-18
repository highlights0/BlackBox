package top.niunaijun.blackboxa.view.xp

import android.app.Activity
import android.content.Intent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.widget.PopupMenu
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import cbfg.rvadapter.RVAdapter
import com.afollestad.materialdialogs.MaterialDialog
import com.afollestad.materialdialogs.list.listItemsMultiChoice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.niunaijun.blackbox.BlackBoxCore
import top.niunaijun.blackbox.core.config.ModuleScopeRules
import top.niunaijun.blackbox.fake.frameworks.BXposedManager
import top.niunaijun.blackboxa.R
import top.niunaijun.blackboxa.bean.XpModuleInfo
import top.niunaijun.blackboxa.databinding.FragmentXpBinding
import top.niunaijun.blackboxa.util.InjectionUtil
import top.niunaijun.blackboxa.util.toast
import top.niunaijun.blackboxa.view.base.LoadingActivity
import top.niunaijun.blackboxa.view.list.ListActivity

class XpFragment : Fragment() {
    private var binding: FragmentXpBinding? = null
    private lateinit var viewModel: XpViewModel
    private lateinit var adapter: RVAdapter<XpModuleInfo>
    private var syncingFramework = false
    private var allModules = emptyList<XpModuleInfo>()
    private var searchQuery = ""
    private var selectedFilter = R.id.filter_all

    private val apkPicker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val source = result.data?.getStringExtra("source")
        if (result.resultCode == Activity.RESULT_OK && source != null) {
            binding?.root?.post {
                if (isAdded) {
                    (activity as? LoadingActivity)?.showLoading()
                    viewModel.installModule(source)
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        searchQuery = savedInstanceState?.getString("modules.query").orEmpty()
        selectedFilter = savedInstanceState?.getInt("modules.filter", R.id.filter_all) ?: R.id.filter_all
        viewModel = ViewModelProvider(this, InjectionUtil.getXpFactory()).get(XpViewModel::class.java)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return FragmentXpBinding.inflate(inflater, container, false).also { binding = it }.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val ui = binding ?: return
        adapter = RVAdapter<XpModuleInfo>(requireContext(), XpAdapter(
            onToggle = { item, enabled -> setModuleEnabled(item, enabled) },
            onMenu = { anchor, item -> showModuleMenu(anchor, item) }
        )).bind(ui.recyclerView)
            .setItemClickListener { _, item, _ -> setModuleEnabled(item, !item.enable) }
            .setItemLongClickListener { anchor, item, _ -> showModuleMenu(anchor, item) }
        ui.recyclerView.layoutManager = LinearLayoutManager(requireContext())
        ui.stateView.showLoading()
        ui.moduleSearch.setText(searchQuery)
        ui.moduleFilters.check(selectedFilter)
        ui.moduleSearch.doAfterTextChanged {
            searchQuery = it?.toString().orEmpty()
            renderModules()
        }
        ui.moduleFilters.setOnCheckedChangeListener { _, checkedId ->
            selectedFilter = checkedId
            renderModules()
        }
        syncFrameworkState()
        ui.enableFramework.setOnCheckedChangeListener { _, enabled ->
            if (!syncingFramework && enabled != BlackBoxCore.get().isXPEnable) {
                BlackBoxCore.get().isXPEnable = enabled
                toast(R.string.restart_module)
            }
        }
        ui.fab.setOnClickListener {
            apkPicker.launch(Intent(requireContext(), ListActivity::class.java).putExtra("onlyShowXp", true))
        }
        viewModel.appsLiveData.observe(viewLifecycleOwner) { modules ->
            if (modules != null) {
                allModules = modules
                renderModules()
            }
        }
        viewModel.resultLiveData.observe(viewLifecycleOwner) { result ->
            if (!result.isNullOrEmpty()) {
                (activity as? LoadingActivity)?.hideLoading()
                toast(result)
                viewModel.resultLiveData.value = null
                viewModel.getInstalledModule()
            }
        }
        renderModules()
    }

    override fun onResume() {
        super.onResume()
        syncFrameworkState()
        refreshModules()
    }

    fun refreshModules() {
        viewModel.getInstalledModule()
    }

    private fun renderModules() {
        val ui = binding ?: return
        val query = searchQuery.trim()
        val matches = allModules.filter {
            query.isEmpty() || it.name.contains(query, ignoreCase = true)
                    || it.packageName.contains(query, ignoreCase = true)
                    || it.desc.contains(query, ignoreCase = true)
        }
        ui.filterAll.text = getString(R.string.modules_filter_all, matches.size)
        ui.filterEnabled.text = getString(R.string.modules_filter_enabled, matches.count { it.enable })
        ui.filterDisabled.text = getString(R.string.modules_filter_disabled, matches.count { !it.enable })
        val visible = matches.filter {
            when (selectedFilter) {
                R.id.filter_enabled -> it.enable
                R.id.filter_disabled -> !it.enable
                else -> true
            }
        }
        adapter.setItems(visible)
        if (visible.isEmpty()) ui.stateView.showEmpty() else ui.stateView.showContent()
    }

    private fun setModuleEnabled(item: XpModuleInfo, enabled: Boolean) {
        if (item.enable == enabled) return
        BlackBoxCore.get().setModuleEnable(item.packageName, enabled)
        item.enable = enabled
        renderModules()
        toast(R.string.restart_module)
    }

    private fun showModuleMenu(anchor: View, item: XpModuleInfo) {
        PopupMenu(requireContext(), anchor).apply {
            inflate(R.menu.menu_module_item)
            setOnMenuItemClickListener {
                when (it.itemId) {
                    R.id.module_scope -> showModuleScope(item)
                    R.id.module_copy_package -> {
                        val clipboard = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.module_package_name), item.packageName))
                        toast(R.string.package_name_copied)
                    }
                    R.id.module_uninstall -> uninstallModule(item.packageName)
                }
                true
            }
        }.show()
    }

    private data class ScopeTarget(val key: String, val name: String, val userId: Int)

    private fun showModuleScope(item: XpModuleInfo) {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val (targets, scope) = withContext(Dispatchers.IO) {
                    val core = BlackBoxCore.get()
                    val userIds = core.users.map { it.id }.filter { it >= 0 }.ifEmpty { listOf(0) }
                    val targets = userIds.flatMap { userId ->
                        core.getInstalledApplications(0, userId).map { app ->
                            ScopeTarget(ModuleScopeRules.target(userId, app.packageName),
                                app.loadLabel(BlackBoxCore.getPackageManager()).toString(), userId)
                        }
                    }.distinctBy { it.key }.sortedWith(compareBy({ it.userId }, { it.name }))
                    targets to BXposedManager.get().getModuleScope(item.packageName)
                }
                if (!isAdded) return@launch
                if (targets.isEmpty()) {
                    MaterialDialog(requireContext()).show {
                        title(text = getString(R.string.module_scope_title, item.name))
                        message(R.string.module_scope_no_apps)
                        positiveButton(R.string.module_scope_all) { saveScope(item.packageName, null) }
                        neutralButton(R.string.module_scope_none) { saveScope(item.packageName, emptyList()) }
                        negativeButton(R.string.cancel)
                    }
                } else {
                    val initial = targets.indices.filter { scope == null || scope.contains(targets[it].key) }.toIntArray()
                    val labels = targets.map { "${it.name} · ${getString(R.string.space_number, it.userId + 1)}" }
                    MaterialDialog(requireContext()).show {
                        title(text = getString(R.string.module_scope_title, item.name))
                        message(R.string.module_scope_hint)
                        listItemsMultiChoice(items = labels, initialSelection = initial,
                            waitForPositiveButton = true, allowEmptySelection = true) { _, indices, _ ->
                            saveScope(item.packageName, indices.map { targets[it].key })
                        }
                        positiveButton(R.string.save_scope)
                        neutralButton(R.string.module_scope_all) { saveScope(item.packageName, null) }
                        negativeButton(R.string.cancel)
                    }
                }
            } catch (error: Exception) {
                if (isAdded) toast(R.string.module_scope_load_failed)
            }
        }
    }

    private fun saveScope(packageName: String, scope: List<String>?) {
        viewLifecycleOwner.lifecycleScope.launch {
            val saved = try {
                withContext(Dispatchers.IO) { BXposedManager.get().setModuleScope(packageName, scope) }
            } catch (error: Exception) { false }
            if (isAdded) toast(if (saved) R.string.module_scope_saved else R.string.module_scope_save_failed)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("modules.query", searchQuery)
        outState.putInt("modules.filter", selectedFilter)
        super.onSaveInstanceState(outState)
    }

    private fun syncFrameworkState() {
        syncingFramework = true
        binding?.enableFramework?.isChecked = BlackBoxCore.get().isXPEnable
        syncingFramework = false
    }

    private fun uninstallModule(packageName: String) {
        MaterialDialog(requireContext()).show {
            title(R.string.uninstall_module)
            message(R.string.uninstall_module_hint)
            positiveButton(R.string.done) {
                (activity as? LoadingActivity)?.showLoading()
                viewModel.unInstallModule(packageName)
            }
            negativeButton(R.string.cancel)
        }
    }

    override fun onDestroyView() {
        binding?.recyclerView?.adapter = null
        binding = null
        super.onDestroyView()
    }
}
