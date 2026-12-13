package com.blackstop;

interface IStopService {
    boolean stopPackage(String packageName);
    void destroy() = 16777114;
}
