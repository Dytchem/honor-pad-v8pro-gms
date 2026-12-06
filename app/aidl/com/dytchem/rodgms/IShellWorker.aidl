package com.dytchem.rodgms;

interface IShellWorker {
    String getStatusJson(String apkPath);
    String runAction(String action, String apkPath);
    void destroy();
}
