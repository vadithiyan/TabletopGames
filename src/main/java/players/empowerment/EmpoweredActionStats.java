package players.empowerment;

import players.mcts.ActionStats;

import java.util.HashSet;
import java.util.Set;

public class EmpoweredActionStats extends ActionStats {

    //Stats for UCTEmpowerment
    public final Set<String> states;
    public int novel;
    public int wins;

    public EmpoweredActionStats(int nPlayers)
    {
        super(nPlayers);
        novel = 0;
        wins = 0;
        states = new HashSet<>();
    }

    @Override
    public EmpoweredActionStats copy() {
        EmpoweredActionStats newStats = new EmpoweredActionStats(totValue.length);
        newStats.nVisits = nVisits;
        newStats.validVisits = validVisits;
        newStats.states.addAll(states);
        newStats.novel = novel;
        newStats.wins = wins;
        System.arraycopy(totValue, 0, newStats.totValue, 0, totValue.length);
        System.arraycopy(squaredTotValue, 0, newStats.squaredTotValue, 0, squaredTotValue.length);
        return newStats;
    }
}
