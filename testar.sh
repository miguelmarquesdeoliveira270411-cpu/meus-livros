#!/bin/sh
# roda os testes no emulador e mostra cada teste no registro
adb logcat -c
adb logcat -v brief TestRunner:I AndroidRuntime:E '*:S' &
timeout 600 gradle :app:connectedDebugAndroidTest --no-daemon -Pandroid.testInstrumentationRunnerArguments.timeout_msec=120000
r=$?
kill $!
exit $r
