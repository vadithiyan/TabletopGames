package players.empowerment;

import core.actions.AbstractAction;

import java.util.*;


public class EmpoweredPlayerDecisionStats {

    final int player;

    List<AbstractAction> actionsFromOpenLoopState = new ArrayList<>();

    final Map<AbstractAction, EmpoweredActionStats> actionValues = new HashMap<>();

    final Set<String> states = new HashSet<>();


    EmpoweredPlayerDecisionStats(int player) {
        this.player = player;
    }

}
