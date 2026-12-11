package com.heimdall.sms

/** Process-wide memory of the stickman, so he does not start over every time a screen is opened or recreated. */
object Stick {
    /** The walk-in at the very first start has been played. */
    var entered = false
    /** Last horizontal position as a fraction of the screen width (-1 = unknown). */
    var mxFrac = -1f
}
