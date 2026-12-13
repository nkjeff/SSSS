package com.blackstop;

interface IStopService {
    boolean stopPackage(String packageName) = 1;
    void destroy() = 16777114;
}
