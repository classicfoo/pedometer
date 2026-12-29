# Pedometer
Original offline Android pedometer, Activity ring design: today's step count, configurable 8,000-step default daily goal, last seven days, and totals/average of recorded days. Steps stay on the phone. It does not import older Huawei Health or Google Fit data. Starts counting once enabled. Native hardware step detector (or cumulative step counter) runs in a visible, pausable foreground service, resumes after boot when permitted. A reboot or sensor reset establishes a fresh counter baseline instead of inventing steps; batched readings across midnight may be attributed to the last step's date. Phone power management and force-stop can interrupt counting; check the tracking status if needed. If hardware does not report steps during sustained detected walking or is unavailable, the app switches to an estimated accelerometer count. This software mode uses more battery (it may keep the CPU awake while the display is off). Status identifies the active source and whether any steps have arrived. No Internet, location, or body-sensor permissions.
Install via Obtainium: https://github.com/classicfoo/pedometer.

## Test on phone
Start tracking, grant physical activity permission, walk with phone for 30–50 steps, verify the ring and today chart; lock screen and walk again, reopen to check counts. Pause, walk, resume, verify paused interval does not count. Change goal, inspect an earlier date, and reboot to check restart and previous-day persistence.

UI icons use Lucide (ISC/MIT notice bundled).
