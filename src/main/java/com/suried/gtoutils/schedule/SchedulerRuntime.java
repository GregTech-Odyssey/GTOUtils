package com.suried.gtoutils.schedule;

import com.suried.gtoutils.scope.Poll;
import com.suried.gtoutils.scope.Scope;

public final class SchedulerRuntime {

    private SchedulerRuntime() {}

    public static boolean sticky(TickScheduler lane) {
        return lane.sticky();
    }

    public static boolean adopt(TickScheduler lane, Scope scope) {
        return lane.adopt(scope);
    }

    public static void release(TickScheduler lane, Scope scope) {
        lane.release(scope);
    }

    public static int nextSalt(TickScheduler lane) {
        return lane.nextSalt();
    }

    public static void settle(TickScheduler lane, CoalescedTask task) {
        lane.settle(task);
    }

    public static void retire(CoalescedTask task) {
        task.retire();
    }

    public static Poll.PollSignal poll(TickScheduler lane, int period, int phase) {
        return lane.poll(period, phase);
    }

    public static void claim(TickScheduler lane) {
        lane.claim();
    }
}
