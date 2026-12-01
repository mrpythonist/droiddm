package com.mrpythonist.droiddm.test

import android.content.Context
import java.io.File

/**
 * A [Context] for JVM unit tests, generated from the API 36 stub
 * by reflection over android.jar (see /tmp/DumpContext.java),
 * so the signatures match the nullability annotations the
 * Kotlin compiler reads. Only the file-system surface is real:
 * [getFilesDir] (and friends) point at [tmpDir], so DataStore
 * and the download directory work on the JVM. Every other
 * method returns a neutral default and must never be called by
 * code under test; if it is, the test fails loudly with an NPE
 * from the `null as T` cast instead of silently doing the
 * wrong thing.
 */
@Suppress("CAST_NEVER_SUCCEEDS", "DEPRECATION")
open class FakeContext(private val tmpDir: File) : Context() {

    init {
        tmpDir.mkdirs()
    }

    override fun getClassLoader(): ClassLoader = null as ClassLoader

    override fun checkPermission(p0: String, p1: Int, p2: Int): Int = 0

    override fun getPackageName(): String = null as String

    override fun getResources(): android.content.res.Resources = null as android.content.res.Resources

    override fun fileList(): Array<String> = null as Array<String>

    override fun bindService(p0: android.content.Intent, p1: android.content.ServiceConnection, p2: Int): Boolean = false

    override fun checkCallingOrSelfPermission(p0: String): Int = 0

    override fun checkCallingOrSelfUriPermission(p0: android.net.Uri, p1: Int): Int = 0

    override fun checkCallingPermission(p0: String): Int = 0

    override fun checkCallingUriPermission(p0: android.net.Uri, p1: Int): Int = 0

    override fun checkSelfPermission(p0: String): Int = 0

    override fun checkUriPermission(p0: android.net.Uri, p1: Int, p2: Int, p3: Int): Int = 0



    override fun createConfigurationContext(p0: android.content.res.Configuration): android.content.Context = null as android.content.Context


    override fun createDeviceProtectedStorageContext(): android.content.Context = null as android.content.Context

    override fun createDisplayContext(p0: android.view.Display): android.content.Context = null as android.content.Context


    override fun databaseList(): Array<String> = null as Array<String>

    override fun deleteDatabase(p0: String): Boolean = false

    override fun deleteFile(p0: String): Boolean = false

    override fun deleteSharedPreferences(p0: String): Boolean = false


    override fun enforceCallingOrSelfUriPermission(p0: android.net.Uri, p1: Int, p2: String) {}


    override fun enforceCallingUriPermission(p0: android.net.Uri, p1: Int, p2: String) {}



    override fun enforceUriPermission(p0: android.net.Uri, p1: Int, p2: Int, p3: Int, p4: String) {}

    override fun getApplicationContext(): android.content.Context = this

    override fun getApplicationInfo(): android.content.pm.ApplicationInfo = null as android.content.pm.ApplicationInfo

    override fun getAssets(): android.content.res.AssetManager = null as android.content.res.AssetManager

    override fun getCacheDir(): java.io.File = tmpDir

    override fun getCodeCacheDir(): java.io.File = tmpDir

    override fun getContentResolver(): android.content.ContentResolver = null as android.content.ContentResolver

    override fun getDataDir(): java.io.File = tmpDir

    override fun getDatabasePath(p0: String): java.io.File = File(tmpDir, p0)

    override fun getDir(p0: String, p1: Int): java.io.File = File(tmpDir, p0).apply { mkdirs() }

    override fun getExternalCacheDir(): java.io.File = tmpDir

    override fun getExternalCacheDirs(): Array<java.io.File> = arrayOf(tmpDir)

    override fun getExternalFilesDir(p0: String?): java.io.File? = tmpDir

    override fun getExternalFilesDirs(p0: String): Array<java.io.File> = arrayOf(tmpDir)

    override fun getExternalMediaDirs(): Array<java.io.File> = arrayOf(tmpDir)

    override fun getFileStreamPath(p0: String): java.io.File = File(tmpDir, p0)

    override fun getFilesDir(): java.io.File = tmpDir

    override fun getMainLooper(): android.os.Looper = null as android.os.Looper

    override fun getNoBackupFilesDir(): java.io.File = tmpDir

    override fun getObbDir(): java.io.File = tmpDir

    override fun getObbDirs(): Array<java.io.File> = arrayOf(tmpDir)

    override fun getPackageCodePath(): String = null as String

    override fun getPackageManager(): android.content.pm.PackageManager = null as android.content.pm.PackageManager

    override fun getPackageResourcePath(): String = null as String

    override fun getSharedPreferences(p0: String, p1: Int): android.content.SharedPreferences = null as android.content.SharedPreferences

    override fun getSystemService(p0: String): Any? = null

    override fun getSystemServiceName(p0: Class<*>): String = null as String

    override fun getTheme(): android.content.res.Resources.Theme = null as android.content.res.Resources.Theme

    override fun getWallpaper(): android.graphics.drawable.Drawable = null as android.graphics.drawable.Drawable

    override fun getWallpaperDesiredMinimumHeight(): Int = 0

    override fun getWallpaperDesiredMinimumWidth(): Int = 0

    override fun grantUriPermission(p0: String, p1: android.net.Uri, p2: Int) {}

    override fun isDeviceProtectedStorage(): Boolean = false

    override fun moveDatabaseFrom(p0: android.content.Context, p1: String): Boolean = false

    override fun moveSharedPreferencesFrom(p0: android.content.Context, p1: String): Boolean = false





    override fun peekWallpaper(): android.graphics.drawable.Drawable = null as android.graphics.drawable.Drawable





    override fun removeStickyBroadcast(p0: android.content.Intent) {}

    override fun removeStickyBroadcastAsUser(p0: android.content.Intent, p1: android.os.UserHandle) {}

    override fun revokeUriPermission(p0: String, p1: android.net.Uri, p2: Int) {}

    override fun revokeUriPermission(p0: android.net.Uri, p1: Int) {}


    override fun sendBroadcast(p0: android.content.Intent) {}


    override fun sendBroadcastAsUser(p0: android.content.Intent, p1: android.os.UserHandle) {}




    override fun sendStickyBroadcast(p0: android.content.Intent) {}

    override fun sendStickyBroadcastAsUser(p0: android.content.Intent, p1: android.os.UserHandle) {}



    override fun setTheme(p0: Int) {}



    override fun startActivities(p0: Array<android.content.Intent>, p1: android.os.Bundle) {}

    override fun startActivities(p0: Array<android.content.Intent>) {}


    override fun startActivity(p0: android.content.Intent) {}

    override fun startForegroundService(p0: android.content.Intent): android.content.ComponentName = null as android.content.ComponentName




    override fun startService(p0: android.content.Intent): android.content.ComponentName = null as android.content.ComponentName

    override fun stopService(p0: android.content.Intent): Boolean = false

    override fun unbindService(p0: android.content.ServiceConnection) {}

    override fun unregisterReceiver(p0: android.content.BroadcastReceiver) {}

    override fun checkUriPermission(p0: android.net.Uri?, p1: String?, p2: String?, p3: Int, p4: Int, p5: Int): Int = 0

    override fun clearWallpaper() {}

    override fun createContextForSplit(p0: String): android.content.Context = null as android.content.Context

    override fun createPackageContext(p0: String, p1: Int): android.content.Context = null as android.content.Context

    override fun enforceCallingOrSelfPermission(p0: String, p1: String?) {}

    override fun enforceCallingPermission(p0: String, p1: String?) {}

    override fun enforcePermission(p0: String, p1: Int, p2: Int, p3: String?) {}

    override fun enforceUriPermission(p0: android.net.Uri?, p1: String?, p2: String?, p3: Int, p4: Int, p5: Int, p6: String?) {}

    override fun openFileInput(p0: String): java.io.FileInputStream = null as java.io.FileInputStream

    override fun openFileOutput(p0: String, p1: Int): java.io.FileOutputStream = null as java.io.FileOutputStream

    override fun openOrCreateDatabase(p0: String, p1: Int, p2: android.database.sqlite.SQLiteDatabase.CursorFactory): android.database.sqlite.SQLiteDatabase = null as android.database.sqlite.SQLiteDatabase

    override fun openOrCreateDatabase(p0: String, p1: Int, p2: android.database.sqlite.SQLiteDatabase.CursorFactory, p3: android.database.DatabaseErrorHandler?): android.database.sqlite.SQLiteDatabase = null as android.database.sqlite.SQLiteDatabase

    override fun registerReceiver(p0: android.content.BroadcastReceiver?, p1: android.content.IntentFilter): android.content.Intent? = null as android.content.Intent?

    override fun registerReceiver(p0: android.content.BroadcastReceiver?, p1: android.content.IntentFilter, p2: Int): android.content.Intent? = null as android.content.Intent?

    override fun registerReceiver(p0: android.content.BroadcastReceiver, p1: android.content.IntentFilter, p2: String?, p3: android.os.Handler?): android.content.Intent? = null as android.content.Intent?

    override fun registerReceiver(p0: android.content.BroadcastReceiver, p1: android.content.IntentFilter, p2: String?, p3: android.os.Handler?, p4: Int): android.content.Intent? = null as android.content.Intent?

    override fun sendBroadcast(p0: android.content.Intent, p1: String?) {}

    override fun sendBroadcastAsUser(p0: android.content.Intent, p1: android.os.UserHandle, p2: String?) {}

    override fun sendOrderedBroadcast(p0: android.content.Intent, p1: String?) {}

    override fun sendOrderedBroadcast(p0: android.content.Intent, p1: String?, p2: android.content.BroadcastReceiver?, p3: android.os.Handler?, p4: Int, p5: String?, p6: android.os.Bundle?) {}

    override fun sendOrderedBroadcastAsUser(p0: android.content.Intent, p1: android.os.UserHandle, p2: String?, p3: android.content.BroadcastReceiver, p4: android.os.Handler?, p5: Int, p6: String?, p7: android.os.Bundle?) {}

    override fun sendStickyOrderedBroadcast(p0: android.content.Intent, p1: android.content.BroadcastReceiver, p2: android.os.Handler?, p3: Int, p4: String?, p5: android.os.Bundle?) {}

    override fun sendStickyOrderedBroadcastAsUser(p0: android.content.Intent, p1: android.os.UserHandle, p2: android.content.BroadcastReceiver, p3: android.os.Handler?, p4: Int, p5: String?, p6: android.os.Bundle?) {}

    override fun setWallpaper(p0: java.io.InputStream) {}

    override fun startActivity(p0: android.content.Intent, p1: android.os.Bundle?) {}

    override fun startInstrumentation(p0: android.content.ComponentName, p1: String?, p2: android.os.Bundle?): Boolean = false

    override fun startIntentSender(p0: android.content.IntentSender, p1: android.content.Intent?, p2: Int, p3: Int, p4: Int) {}

    override fun startIntentSender(p0: android.content.IntentSender, p1: android.content.Intent?, p2: Int, p3: Int, p4: Int, p5: android.os.Bundle?) {}

    override fun setWallpaper(p0: android.graphics.Bitmap) {}

}
