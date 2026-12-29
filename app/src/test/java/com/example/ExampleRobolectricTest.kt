package com.example

import android.app.Application
import android.content.Context
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.example.game.viewmodel.GameViewModel
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun `create GameViewModel via AndroidViewModelFactory`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val vm = ViewModelProvider.AndroidViewModelFactory.getInstance(app)
      .create(GameViewModel::class.java)
    assertNotNull(vm)
  }

  @Test
  fun `launch MainActivity create and resume`() {
    val controller = Robolectric.buildActivity(MainActivity::class.java)
      .create()
      .start()
      .resume()
    assertNotNull(controller.get())
    controller.pause().stop().destroy()
  }

  @Test
  fun `generate all 30 levels and step physics across modes`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val vm = ViewModelProvider.AndroidViewModelFactory.getInstance(app)
      .create(GameViewModel::class.java)
    for (mode in com.example.game.model.GameMode.entries) {
      val levels = if (mode == com.example.game.model.GameMode.CRAZY_RACE) (1..30) else listOf(1, 15, 30)
      for (lvl in levels) {
        vm.launchMatch(lvl, mode, practice = true, tournament = false)
        repeat(10) {
          vm.physics.step(1f / 60f)
        }
      }
    }
    vm.returnToLobby()
  }
}
