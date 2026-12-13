package dev.communicator.helmchatrisen.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import timber.log.Timber

/** Package of the official Jitsi Meet app, which claims `meet.jit.si` App Links. */
internal const val JITSI_MEET_APP_PACKAGE = "org.jitsi.meet"

/**
 * Packages that answer `meet.jit.si` links but are not browsers. Opening a room in the official
 * Jitsi Meet app leaves HelmChatRisen without a way back, so it is skipped when no default browser
 * can be resolved.
 */
private val NON_BROWSER_LINK_HANDLERS = setOf(JITSI_MEET_APP_PACKAGE)

/**
 * Opens [url] in the system browser instead of letting another installed app take the link over.
 *
 * A plain `ACTION_VIEW` intent for a `meet.jit.si` room is claimed by the native Jitsi Meet app
 * when it is installed. Resolving the browser first and setting it as the intent package keeps the
 * moderator sign-in in the browser, so the rider can return to this app and join the started room.
 *
 * @param context context used to resolve the browser and start the intent.
 * @param url the web address to open.
 */
internal fun openInExternalBrowser(context: Context, url: Uri) {
    val viewIntent = Intent(Intent.ACTION_VIEW, url)
        .addCategory(Intent.CATEGORY_BROWSABLE)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    val browserPackage = resolveBrowserPackage(context, viewIntent)
    if (browserPackage != null) {
        try {
            context.startActivity(Intent(viewIntent).setPackage(browserPackage))
            return
        } catch (exception: ActivityNotFoundException) {
            Timber.w(exception, "Browser %s refused %s", browserPackage, url)
            return
        }
    }

    Timber.w("No safe external browser found for %s", url)
}

/**
 * Resolves the package that should open [viewIntent] on this device.
 *
 * @param context context that provides the package manager and this app's package name.
 * @param viewIntent the `ACTION_VIEW` intent for the URL.
 * @return the package to launch, or `null` when no suitable handler is installed.
 */
private fun resolveBrowserPackage(context: Context, viewIntent: Intent): String? {
    val packageManager = context.packageManager
    val defaultBrowser = packageManager.resolveActivity(
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_BROWSER),
        0,
    )?.activityInfo?.packageName

    return selectBrowserPackage(
        defaultBrowser = defaultBrowser,
        viewHandlers = packageManager.queryIntentActivities(viewIntent, 0)
            .mapNotNull { it.activityInfo?.packageName },
        ownPackage = context.packageName,
    )
}

/**
 * Chooses the package that should open an external link.
 *
 * The default browser is preferred because it is the only app that declares
 * [Intent.CATEGORY_APP_BROWSER]. Otherwise the first link handler that is neither this app nor the
 * official Jitsi Meet app is used, so a `meet.jit.si` link never leaves HelmChatRisen for the
 * native Jitsi UI.
 *
 * @param defaultBrowser package that declares [Intent.CATEGORY_APP_BROWSER], or `null`.
 * @param viewHandlers packages that handle the link, in the platform's preference order.
 * @param ownPackage package of this app, which never handles its own external links.
 * @return the package to launch, or `null` when every candidate is excluded.
 */
internal fun selectBrowserPackage(
    defaultBrowser: String?,
    viewHandlers: List<String>,
    ownPackage: String,
): String? {
    if (defaultBrowser != null &&
        defaultBrowser != ownPackage &&
        defaultBrowser !in NON_BROWSER_LINK_HANDLERS
    ) {
        return defaultBrowser
    }

    return viewHandlers.firstOrNull { packageName ->
        packageName != ownPackage && packageName !in NON_BROWSER_LINK_HANDLERS
    }
}
