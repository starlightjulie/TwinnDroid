package com.twinndroid.install;

interface IShellService {
    void destroy() = 16777114;

    String installApks(in List<ParcelFileDescriptor> apks, in long[] sizes) = 1;

    String allowAppOp(String packageName, String op) = 2;

    /** How many clone profiles Android allows per user: 0 if none, -1 if there's no limit. */
    int cloneLimit() = 3;

    /** "Success:<userId>" or "Failure: ...". */
    String createSpace(int parentUserId, int number) = 4;

    String removeSpace(int userId) = 5;

    String installExisting(String packageName, int userId) = 6;

    String uninstallFromSpace(String packageName, int userId) = 7;

    String startSpace(int userId) = 8;

    /** One line per TwinnDroid space: "<userId>|<number>|<package>,<package>,..." (apps you installed). */
    String listSpaces() = 9;

    /** Starts [component] ("pkg/.Class"), waits [seconds] (3 to 10), then returns "ALIVE" or "DEAD" and that app's log lines, one per line. */
    String testLaunch(String component, int seconds) = 10;

    /** Stops a TwinnDroid space without removing it. "Success" or an error. */
    String stopSpace(int userId) = 11;

    /** Comma-separated ids of the users that are running. */
    String runningUsers() = 12;

    /** Takes built-in apps with an icon out of a TwinnDroid space, apart from [keep] (see SpaceTrim). "Success:<count>" or "Failure: ...". */
    String trimSpace(int userId, in List<String> keep) = 13;
}
