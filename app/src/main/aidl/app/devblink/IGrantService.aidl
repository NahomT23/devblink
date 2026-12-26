package app.devblink;

interface IGrantService {
    // Transaction number Shizuku reserves for stopping the helper.
    void destroy() = 16777114;

    boolean grant() = 1;
}
