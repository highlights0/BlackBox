package top.niunaijun.blackboxa.view.main

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Build
import android.view.Menu
import android.view.MenuItem
import android.view.View
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import top.niunaijun.blackboxa.R
import top.niunaijun.blackboxa.databinding.ActivityMainBinding
import top.niunaijun.blackboxa.util.inflate
import top.niunaijun.blackboxa.view.apps.AppsPageFragment
import top.niunaijun.blackboxa.view.base.LoadingActivity
import top.niunaijun.blackboxa.view.setting.SettingFragment
import top.niunaijun.blackboxa.view.xp.XpFragment

/** A single home screen with three persistent, independent destinations. */
class MainActivity : LoadingActivity() {
    private val viewBinding: ActivityMainBinding by inflate()
    private var selectedSection = R.id.nav_apps

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(viewBinding.root)
        window.statusBarColor = ContextCompat.getColor(this, R.color.ui_background)
        window.navigationBarColor = ContextCompat.getColor(this, R.color.ui_navigation)
        if (Build.VERSION.SDK_INT >= 23) {
            window.decorView.systemUiVisibility = window.decorView.systemUiVisibility or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        }
        if (Build.VERSION.SDK_INT >= 26) {
            window.decorView.systemUiVisibility = window.decorView.systemUiVisibility or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        }
        initToolbar(viewBinding.toolbarLayout.toolbar, R.string.nav_apps)
        val initialSection = savedInstanceState?.getInt(STATE_SECTION)
            ?: intent.getIntExtra(EXTRA_SECTION, R.id.nav_apps)
        viewBinding.bottomNavigation.selectedItemId = validSection(initialSection)
        viewBinding.bottomNavigation.setOnItemSelectedListener { showSection(it) }
        showSection(validSection(initialSection))
    }

    private fun showSection(section: Int): Boolean {
        if (supportFragmentManager.isStateSaved) return false
        val tag = when (section) {
            R.id.nav_modules -> "home.modules"
            R.id.nav_settings -> "home.settings"
            else -> "home.apps"
        }
        val target = supportFragmentManager.findFragmentByTag(tag) ?: when (section) {
            R.id.nav_modules -> XpFragment()
            R.id.nav_settings -> SettingFragment()
            else -> AppsPageFragment()
        }
        val transaction = supportFragmentManager.beginTransaction().setReorderingAllowed(true)
        for (fragment in supportFragmentManager.fragments) {
            if (fragment.tag?.startsWith("home.") == true && fragment !== target) {
                transaction.hide(fragment).setMaxLifecycle(fragment, Lifecycle.State.STARTED)
            }
        }
        if (!target.isAdded) transaction.add(R.id.page_container, target, tag)
        else transaction.show(target)
        transaction.setMaxLifecycle(target, Lifecycle.State.RESUMED)
            .setPrimaryNavigationFragment(target).commitNow()
        selectedSection = validSection(section)
        supportActionBar?.setTitle(when (selectedSection) {
            R.id.nav_modules -> R.string.nav_modules
            R.id.nav_settings -> R.string.nav_settings
            else -> R.string.nav_apps
        })
        invalidateOptionsMenu()
        return true
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        if (selectedSection == R.id.nav_modules) menuInflater.inflate(R.menu.menu_modules, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == R.id.modules_refresh) {
            (supportFragmentManager.findFragmentByTag("home.modules") as? XpFragment)?.refreshModules()
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        if (intent != null) {
            setIntent(intent)
            viewBinding.bottomNavigation.selectedItemId = validSection(intent.getIntExtra(EXTRA_SECTION, R.id.nav_apps))
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt(STATE_SECTION, selectedSection)
        super.onSaveInstanceState(outState)
    }

    override fun onBackPressed() {
        if (selectedSection != R.id.nav_apps) viewBinding.bottomNavigation.selectedItemId = R.id.nav_apps
        else super.onBackPressed()
    }

    private fun validSection(section: Int): Int = when (section) {
        R.id.nav_modules, R.id.nav_settings -> section
        else -> R.id.nav_apps
    }

    companion object {
        private const val STATE_SECTION = "home.section"
        private const val EXTRA_SECTION = "home.destination"

        fun start(context: Context, section: Int = R.id.nav_apps) {
            val intent = Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_SECTION, section)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }
}
