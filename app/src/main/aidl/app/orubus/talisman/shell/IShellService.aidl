package app.orubus.talisman.shell;

/**
 * Shizuku user service: runs inside the shell (root/ADB) context so Talisman
 * can grant itself system-level permissions after the user starts Shizuku
 * via wireless debugging.
 */
interface IShellService {
    String exec(String command);
    void exit();
}
