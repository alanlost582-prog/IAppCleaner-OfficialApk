package com.example.shizuku;

interface IShizukuShellService {
    String runCommand(String command);
    int getUid();
    void destroy();
}
