package com.honeypotato.pitchperfect

import android.net.Uri

internal const val signInCallback="com.honeypotato.pitchperfect://auth/login"
internal val emailLinkPath="/auth/v1/otp?redirect_to="+java.net.URLEncoder.encode(signInCallback,"UTF-8")
internal const val linkExpired="This link couldn’t sign you in. Open the latest email on this phone or request a new link."

internal fun isEmailCallback(uri:Uri):Boolean = uri.isHierarchical &&
    uri.scheme=="com.honeypotato.pitchperfect" && uri.encodedAuthority=="auth" && uri.encodedPath=="/login"

internal fun emailCode(uri:Uri):String? {
    if(!isEmailCallback(uri) || !uri.fragment.isNullOrEmpty() || uri.getQueryParameter("error")!=null)return null
    return uri.getQueryParameters("code").singleOrNull()?.takeIf{it.matches(Regex("[A-Za-z0-9._~-]{12,512}"))}
}
