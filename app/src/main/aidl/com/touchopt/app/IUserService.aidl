package com.touchopt.app;

// This interface runs INSIDE the elevated process Shizuku starts for us
// (same privilege level as `adb shell`). MainActivity never touches the
// shell directly — it only calls these methods across the binder.
interface IUserService {

    // Runs one shell command and returns its combined stdout+stderr.
    // AIDL requires EITHER all methods to have an explicit transaction id
    // OR none of them — since destroy() below needs a fixed id (Shizuku's
    // runtime calls it directly by that code), this one needs an explicit
    // id too.
    String execCommand(String command) = 1;

    // Shizuku calls this by this exact, fixed transaction code to clean
    // the process up when the app unbinds — do not renumber it.
    void destroy() = 16777114;
}
