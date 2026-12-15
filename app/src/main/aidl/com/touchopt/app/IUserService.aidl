package com.touchopt.app;

// This interface runs INSIDE the elevated process Shizuku starts for us
// (same privilege level as `adb shell`). MainActivity never touches the
// shell directly — it only calls these methods across the binder.
interface IUserService {

    // Runs one shell command and returns its combined stdout+stderr.
    String execCommand(String command);

    // Lets Shizuku clean the process up when the app unbinds.
    void destroy() = 16777114;
}
