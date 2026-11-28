package com.damon.mobilebox.ui.main

import android.content.Intent
import android.os.SystemClock
import android.graphics.Rect
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 外壳冒烟：底部四个 Tab、设置页的主题弹窗、我的页的统计区块。
 *
 * 只断言「稳定可见的结构」，不断言网络内容 —— 数据对不对由 JVM 单测与真机抽查负责，
 * 这里负责的是「改完之后界面还在、还能点」。
 *
 * 为什么用 UiAutomator 而不是 Compose 的 ui-test / Espresso：本机是 API 37，
 * Espresso 3.5/3.6 在 `Espresso.onIdle` 里反射 `InputManager.getInstance()`，
 * 那个方法在新 SDK 已经移除，一调就崩。UiAutomator 走无障碍树 + 真实触摸注入，
 * 与 Compose/Espresso 的 idling 无关，换台新机器也不会因为这个原因红。
 *
 * 断言用 `hasObject`（元素在无障碍树里）而不是像素比对：Home 页常驻 Ken Burns
 * 这类无限动画，任何「等界面静止」的写法都会永远等下去。
 */
@RunWith(AndroidJUnit4::class)
class ShellSmokeTest {

    private lateinit var device: UiDevice
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun launchShell() {
        device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        // 屏幕熄灭时无障碍树整棵为空，断言会「元素不存在」——那不是应用的问题。
        // 冒烟用例在任何状态下都该能跑起来，所以先唤醒并解锁。
        device.wakeUp()
        // 不用 waitForIdle：首页常驻无限动画，它只会耗到超时（RULES 仪器化第 2 条）
        SystemClock.sleep(TAB_SETTLE_MS)
        val intent = Intent(
            ApplicationProvider.getApplicationContext(),
            MainActivity::class.java
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        scenario = ActivityScenario.launch(intent)
        // 应用会恢复上次所在的页面：可能停在详情页、播放器或搜索页，那些页面没有底部导航，
        // 直接断言外壳会红得莫名其妙（B35 真机就是这样：停在直播播放页，屏幕黑着转圈）。
        // 先给外壳一点时间，没出来就一路 BACK 退回去，退不回去才算失败。
        if (device.wait(Until.hasObject(By.text("我的")), SHELL_TIMEOUT_MS)) return
        repeat(BACK_STEPS) {
            device.pressBack()
            SystemClock.sleep(BACK_SETTLE_MS)
            if (device.hasObject(By.text("我的"))) return
        }
        error("外壳 30 秒内没有出现（连按返回 ${BACK_STEPS} 次也没退到外壳）")
    }

    @After
    fun closeShell() {
        scenario?.close()
    }

    /** 点底部 Tab：无障碍树里同名文字可能还有页头，这里点第一个（导航项在最底部）。 */
    private fun tapTab(label: String) {
        val nodes = device.findObjects(By.text(label))
        val target = nodes.lastOrNull { it.visibleBounds.top > device.displayHeight / 2 }
            ?: nodes.firstOrNull()
            ?: error("找不到 Tab: $label")
        target.click()
        // 固定短等待：这些页面常驻无限动画，`waitForIdle` 每次都只能耗到超时
        SystemClock.sleep(TAB_SETTLE_MS)
    }

    private fun assertVisible(text: String) {
        assertTrue("界面上没有「$text」", device.wait(Until.hasObject(By.text(text)), CONTENT_TIMEOUT_MS))
    }

    /**
     * 把设置页里的某一行滚进视野再返回。
     *
     * 设置页是 LazyColumn：没滚到的行根本不在合成树里，无障碍树自然也找不到，
     * 直接 `findObject` 只会拿到 null —— B27 首次真机跑就是栽在这个 NPE 上。
     * 滚动条节点优先（只滚列表，不碰整屏），拿不到再退回整屏滑动。
     */
    private fun revealSettingRow(text: String): UiObject2 {
        device.wait(Until.findObject(By.text(text)), 1_000)?.let { return it }
        val bounds = device.findObject(By.scrollable(true))?.visibleBounds
            ?: Rect(0, 0, device.displayWidth, device.displayHeight)
        val x = bounds.centerX()
        val fromY = bounds.top + (bounds.height() * 0.8f).toInt()
        val toY = bounds.top + (bounds.height() * 0.25f).toInt()
        repeat(SCROLL_STEPS) {
            device.swipe(x, fromY, x, toY, SWIPE_STEPS)
            // 等「元素出现」而不是等「界面静止」：首页那类常驻动画永远静不下来（RULES 仪器化第 2 条）
            device.wait(Until.findObject(By.text(text)), SCROLL_SETTLE_MS)?.let { return it }
        }
        error("设置页滚到底也找不到「$text」")
    }

    @Test
    fun everyTabRendersItsOwnLandmark() {
        tapTab("直播")
        assertVisible("LIVE")

        tapTab("我的")
        assertVisible("累计观看时长")

        tapTab("设置")
        assertVisible("影视数据源")

        // 回主页：内容依赖网络，只要求外壳还在
        tapTab("主页")
        assertVisible("我的")
    }

    @Test
    fun rapidTabSwitchingKeepsShellAlive() {
        repeat(2) {
            tapTab("设置")
            tapTab("直播")
            tapTab("我的")
            tapTab("主页")
        }
        tapTab("设置")
        assertVisible("影视数据源")
    }

    @Test
    fun themeDialogOpensAndCancelsWithoutChangingPreference() {
        tapTab("设置")
        revealSettingRow("深浅色主题模式").click()
        assertVisible("选择主题")
        assertVisible("浅色模式")
        assertVisible("深色模式")

        // 只取消、不改档：冒烟用例不碰用户的主题偏好
        device.findObject(By.text("取消")).click()
        assertTrue(
            "取消后主题弹窗仍然在",
            device.wait(Until.gone(By.text("选择主题")), CONTENT_TIMEOUT_MS)
        )
    }

    @Test
    fun profileRendersStatsAndListSections() {
        tapTab("我的")
        assertVisible("累计观看时长")
        assertVisible("历史观看")
        assertVisible("追剧清单")
    }

    private companion object {
        const val BACK_STEPS = 4
        const val BACK_SETTLE_MS = 1_200L
        const val SHELL_TIMEOUT_MS = 30_000L
        const val CONTENT_TIMEOUT_MS = 10_000L

        /** 设置页最长能滚几屏：主题行在所有订阅 / 刮削条目之后，留够余量。 */
        const val SCROLL_STEPS = 8
        const val SWIPE_STEPS = 20
        const val TAB_SETTLE_MS = 400L

        /** 每次滑动后等这一行合成出来的时间。 */
        const val SCROLL_SETTLE_MS = 400L
    }
}
