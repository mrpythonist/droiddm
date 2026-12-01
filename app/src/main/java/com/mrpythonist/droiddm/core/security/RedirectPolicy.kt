package com.mrpythonist.droiddm.core.security

import com.mrpythonist.droiddm.core.download.UrlValidator
import java.net.URI

/**
 * Redirect policy for downloads (Phase 8).
 *
 * OkHttp's automatic redirect handling was the unsafe part of the
 * download path: it follows up to 20 hops and allows an HTTPS URL to
 * be redirected down to plain HTTP. The engine now disables
 * OkHttp's automatic redirects and follows them itself, one hop at a
 * time, under these rules:
 *
 * - At most [MAX_HOPS] hops. A server that redirects forever is
 *   refused, not followed.
 * - The target must be a downloadable URL in its own right: it is
 *   re-run through [UrlValidator], so a redirect to a `file:` or
 *   `javascript:` URL, to a URL with embedded credentials, or to a
 *   bare host with no file path is refused.
 * - No scheme downgrade: an HTTPS download may not be redirected to
 *   plain HTTP. An HTTP download may upgrade to HTTPS.
 * - A relative `Location` (the common case) is resolved against the
 *   URL that produced it.
 * - A cross-host redirect is allowed: CDNs and signed-link hosts
 *   legitimately live on another host. The scheme and validation
 *   rules above are what protect the hop, not the host.
 *
 * Pure logic, no Android dependency, unit-tested.
 */
object RedirectPolicy {

    /** A redirect chain longer than this is refused. */
    const val MAX_HOPS = 5

    sealed interface Decision {
        /** Follow the redirect to [url] (already normalised). */
        data class Follow(val url: String) : Decision

        /** Refuse the redirect; [reason] is shown to the user. */
        data class Refuse(val reason: String) : Decision
    }

    /**
     * Decides what to do with a redirect from [currentUrl] to
     * [location] (the raw `Location` header value, absolute or
     * relative), with [hopsUsed] redirects already followed.
     */
    fun next(currentUrl: String, location: String?, hopsUsed: Int): Decision {
        if (hopsUsed >= MAX_HOPS) {
            return Decision.Refuse(
                "The server redirected too many times ($MAX_HOPS).",
            )
        }
        if (location.isNullOrBlank()) {
            return Decision.Refuse(
                "The server sent a redirect with no destination.",
            )
        }
        val current = try {
            URI(currentUrl)
        } catch (_: Exception) {
            return Decision.Refuse("The download link is no longer valid.")
        }
        val resolved = try {
            current.resolve(location.trim())
        } catch (_: Exception) {
            return Decision.Refuse("The server redirected to an invalid link.")
        }
        val target = when (val result = UrlValidator.validate(resolved.toString())) {
            is UrlValidator.Result.Invalid -> return Decision.Refuse(result.reason)
            is UrlValidator.Result.Valid -> result.normalized
        }
        val currentScheme = current.scheme?.lowercase()
        val targetScheme = try {
            URI(target).scheme?.lowercase()
        } catch (_: Exception) {
            null
        }
        if (currentScheme == "https" && targetScheme == "http") {
            return Decision.Refuse(
                "The server tried to move this download from a secure " +
                    "connection to an insecure one, so the download was stopped.",
            )
        }
        return Decision.Follow(target)
    }

    /** True when [code] is a redirect status the engine follows. */
    fun isRedirect(code: Int): Boolean =
        code == 301 || code == 302 || code == 303 || code == 307 || code == 308
}
