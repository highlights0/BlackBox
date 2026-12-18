package top.niunaijun.blackboxa.view.apps

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.edit
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.viewpager2.widget.ViewPager2
import com.afollestad.materialdialogs.MaterialDialog
import com.afollestad.materialdialogs.input.input
import top.niunaijun.blackbox.BlackBoxCore
import top.niunaijun.blackboxa.R
import top.niunaijun.blackboxa.app.AppManager
import top.niunaijun.blackboxa.databinding.FragmentAppsPageBinding
import top.niunaijun.blackboxa.util.InjectionUtil
import top.niunaijun.blackboxa.util.Resolution
import top.niunaijun.blackboxa.util.toast
import top.niunaijun.blackboxa.view.base.LoadingActivity
import top.niunaijun.blackboxa.view.list.ListActivity
import top.niunaijun.blackboxa.view.main.UserSpaceIds
import top.niunaijun.blackboxa.view.main.ViewPagerAdapter

/** The apps tab owns virtual-user paging and its import result, not page indexes. */
class AppsPageFragment : Fragment() {
    private var binding: FragmentAppsPageBinding? = null
    private lateinit var pagerAdapter: ViewPagerAdapter
    private lateinit var importViewModel: AppsViewModel
    private var userIds = emptyList<Int>()
    private var selectedUserId = 0
    private var importUserId = 0

    private val pageCallback = object : ViewPager2.OnPageChangeCallback() {
        override fun onPageSelected(position: Int) {
            if (position !in userIds.indices) return
            selectedUserId = userIds[position]
            updateSpaceName()
            showFloatButton(true)
        }
    }

    private val apkPicker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val source = result.data?.getStringExtra("source")
            val userId = result.data?.getIntExtra("userID", importUserId) ?: importUserId
            if (source != null && userId >= 0) {
                binding?.root?.post {
                    if (isAdded) {
                        (activity as? LoadingActivity)?.showLoading()
                        selectedUserId = userId
                        importViewModel.install(source, userId)
                    }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        selectedUserId = savedInstanceState?.getInt("apps.user", 0) ?: selectedUserId
        importUserId = savedInstanceState?.getInt("apps.importUser", selectedUserId) ?: selectedUserId
        importViewModel = ViewModelProvider(this, InjectionUtil.getAppsFactory()).get(AppsViewModel::class.java)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return FragmentAppsPageBinding.inflate(inflater, container, false).also { binding = it }.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val ui = binding ?: return
        pagerAdapter = ViewPagerAdapter(this)
        ui.viewPager.adapter = pagerAdapter
        ui.viewPager.registerOnPageChangeCallback(pageCallback)
        scanUsers()
        ui.dotsIndicator.setViewPager2(ui.viewPager)
        ui.editSpace.setOnClickListener { renameSpace() }
        ui.spaceName.setOnClickListener { renameSpace() }
        ui.fab.setOnClickListener {
            importUserId = selectedUserId
            val intent = Intent(requireContext(), ListActivity::class.java).putExtra("userID", importUserId)
            apkPicker.launch(intent)
        }
        importViewModel.resultLiveData.observe(viewLifecycleOwner) { result ->
            if (!result.isNullOrEmpty()) {
                (activity as? LoadingActivity)?.hideLoading()
                toast(result)
                importViewModel.resultLiveData.value = null
                scanUsers()
                refreshSelectedApps()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        scanUsers()
        refreshSelectedApps()
    }

    fun scanUsers() {
        val ui = binding ?: return
        val desiredUserId = selectedUserId
        userIds = UserSpaceIds.withEmptySpace(BlackBoxCore.get().users.map { it.id })
        pagerAdapter.replaceData(userIds)
        val position = userIds.indexOf(desiredUserId).takeIf { it >= 0 } ?: 0
        selectedUserId = userIds[position]
        if (ui.viewPager.currentItem != position) ui.viewPager.setCurrentItem(position, false)
        updateSpaceName()
    }

    private fun updateSpaceName() {
        val ui = binding ?: return
        val remark = AppManager.mRemarkSharedPreferences.getString("Remark$selectedUserId", null)
        ui.spaceName.text = if (!remark.isNullOrBlank()) remark
            else getString(R.string.space_number, selectedUserId + 1)
        ui.spaceName.contentDescription = "${getString(R.string.space_number, selectedUserId + 1)}：${ui.spaceName.text}"
    }

    private fun renameSpace() {
        val ui = binding ?: return
        val userId = selectedUserId
        MaterialDialog(requireContext()).show {
            title(res = R.string.userRemark)
            input(hintRes = R.string.userRemark, prefill = ui.spaceName.text) { _, value ->
                AppManager.mRemarkSharedPreferences.edit { putString("Remark$userId", value.toString().trim()) }
                updateSpaceName()
            }
            positiveButton(res = R.string.done)
            negativeButton(res = R.string.cancel)
        }
    }

    private fun refreshSelectedApps() {
        (childFragmentManager.findFragmentByTag("f$selectedUserId") as? AppsFragment)?.refreshApps()
    }

    fun showFloatButton(show: Boolean) {
        val ui = binding ?: return
        val distance = Resolution.convertDpToPixel(120F, requireContext())
        ui.fab.isEnabled = show
        ui.fab.animate().translationY(if (show) 0f else distance).alpha(if (show) 1f else 0f)
            .setDuration(200L).start()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("apps.user", selectedUserId)
        outState.putInt("apps.importUser", importUserId)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroyView() {
        binding?.viewPager?.unregisterOnPageChangeCallback(pageCallback)
        binding?.viewPager?.adapter = null
        binding = null
        super.onDestroyView()
    }
}
