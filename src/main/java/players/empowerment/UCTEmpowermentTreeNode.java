package players.empowerment;

import core.AbstractForwardModel;
import core.AbstractGameState;
import core.actions.AbstractAction;
import core.interfaces.IStateFeatureVector;
import core.interfaces.IStateKey;
import utilities.ElapsedCpuTimer;

import java.util.*;

import static players.PlayerConstants.*;

public class UCTEmpowermentTreeNode
{
    UCTEmpowermentTreeNode root;
    UCTEmpowermentTreeNode parent;

    protected  AbstractGameState state;
    protected AbstractGameState openLoopState;
    protected int depth = 0;
    protected Random rnd;
    protected UCTEmpowermentParams params;
    protected AbstractForwardModel forwardModel;
    protected AbstractAction actionToReach;
    protected int nVisits = 0;
    protected int fmCallsCount = 0;
    protected int copyCount = 0;

    protected int decisionPlayer;

    protected final Map<Integer, EmpoweredPlayerDecisionStats> statsByPlayer = new HashMap<>();
    Map<AbstractAction, UCTEmpowermentTreeNode[]> children = new HashMap<>();


    protected UCTEmpowermentTreeNode()
    {

    }

    public static UCTEmpowermentTreeNode createRootNode(UCTEmpowermentPlayer player, AbstractGameState gameState, Random rnd)
    {
        UCTEmpowermentTreeNode retValue = new UCTEmpowermentTreeNode();
        retValue.params = player.getParameters();
        retValue.forwardModel = player.getForwardModel();
        retValue.rnd = rnd;
        retValue.instantiate(null, null, gameState);
        return retValue;
    }

    protected void instantiate(UCTEmpowermentTreeNode parent, AbstractAction actionToReach, AbstractGameState rootState)
    {
        this.parent = parent;
        this.root = parent == null? this : parent.root;
        this.params = root.params;
        this.forwardModel = root.forwardModel;
        this.rnd = root.rnd;
        if (params == null || forwardModel == null || rnd == null)
            throw new IllegalStateException("createRootNode must set params, forwardModel and rnd on the root before instantiate");

        this.actionToReach = actionToReach;
        this.nVisits = 0;
        this.fmCallsCount = 0;
        this.copyCount = 0;
        this.statsByPlayer.clear();
        this.children.clear();

        if (parent == null)
        {
            this.state = rootState.copy();
            depth = 0;
            decisionPlayer = rootState.getCurrentPlayer();
            setActionsFromOpenLoopState(state);
        }
        else
        {
            this.state = rootState;
            depth = parent.depth + 1;
            decisionPlayer = parent.decisionPlayer;
            setActionsFromOpenLoopState(rootState);
        }
    }
    void search(long initialisationTime)
    {
        long remaining;
        int remainingLimit = params.breakMS;
        ElapsedCpuTimer elapsedTimer = new ElapsedCpuTimer();
        if (params.budgetType == BUDGET_TIME)
            elapsedTimer.setMaxTimeMillis(params.budget - initialisationTime);

        int numIters = 0;
        boolean stop = false;
        while (!stop)
        {
            setActionsFromOpenLoopState(state.copy());
            copyCount++;

            oneSearchIteration();

            numIters++;
            stop = switch (params.budgetType)
            {
                case BUDGET_TIME ->
                {
                    remaining = elapsedTimer.remainingTimeMillis();
                    double avgTimeTaken = (double) elapsedTimer.elapsedMillis() / numIters;
                    yield remaining <= 2 * avgTimeTaken || remaining <= remainingLimit;
                }
                case BUDGET_ITERATIONS -> numIters >= params.budget;
                case BUDGET_FM_CALLS -> fmCallsCount > params.budget || numIters > params.budget;
                case BUDGET_COPY_CALLS -> copyCount > params.budget || numIters > params.budget;
                case BUDGET_FMANDCOPY_CALLS -> (copyCount + fmCallsCount) > params.budget || numIters > params.budget;
            };
        }
    }

    protected void oneSearchIteration()
    {
        UCTEmpowermentTreeNode selected = treePolicy();
        selected.backUp(selected.evaluateLeafNodes());
    }

    protected UCTEmpowermentTreeNode treePolicy()
    {
        UCTEmpowermentTreeNode cur = this;

        while (cur.hasDecisionToMakeInTree() && cur.depth < uctDepth())
        {
            AbstractAction chosen = cur.treePolicyAction();
            cur.advanceState(cur.openLoopState, chosen);

            UCTEmpowermentTreeNode nextNode = cur.nextNodeInTree(chosen);
            if (nextNode == null)
                nextNode = cur.expandNode(chosen, cur.openLoopState);
            cur = nextNode;
        }
        return cur;
    }

    protected boolean hasDecisionToMakeInTree()
    {
        return openLoopState.isNotTerminalForPlayer(decisionPlayer)
                && !statsFor(decisionPlayer).actionsFromOpenLoopState.isEmpty();
    }

    protected void advanceState(AbstractGameState gs, AbstractAction act)
    {
        forwardModel.next(gs, act.copy());
        root.fmCallsCount++;
        if (gs.getPlayerResults()[decisionPlayer] == core.CoreConstants.GameResult.WIN_GAME)
            statsFor(decisionPlayer).actionValues.get(act).wins++;
        if (depth + 1 < uctDepth())
            advanceToTurnOfPlayer(gs, decisionPlayer);
    }

    int uctDepth()
    {
        return params.horizon + 1 - fullExpansionSteps();
    }

    int fullExpansionSteps()
    {
        return Math.min(Math.max(params.fullExpansion, 0), params.horizon);
    }

    private List<String> evaluateLeafNodes()
    {
        List<String> keys = new ArrayList<>();
        int k = fullExpansionSteps();

        if (k > 0 && depth == uctDepth() && openLoopState.isNotTerminalForPlayer(decisionPlayer)
                && advanceToTurnOfPlayer(openLoopState, decisionPlayer))
            expandFully(openLoopState, decisionPlayer, k, keys);
        else
            keys.add(stateKeyFor(openLoopState, decisionPlayer));

        return keys;
    }

    private void expandFully(AbstractGameState gs, int playerId, int stepsLeft, List<String> keys)
    {
        List<AbstractAction> actions = stepsLeft > 0 && gs.isNotTerminalForPlayer(playerId)
                ? forwardModel.computeAvailableActions(gs, params.actionSpace)
                : Collections.emptyList();
        if (actions.isEmpty())
        {
            keys.add(stateKeyFor(gs, playerId));
            return;
        }
        for (AbstractAction action : actions)
        {
            AbstractGameState next = gs.copy();
            root.copyCount++;
            forwardModel.next(next, action.copy());
            root.fmCallsCount++;
            if (stepsLeft > 1 && !advanceToTurnOfPlayer(next, playerId))
            {
                keys.add(stateKeyFor(next, playerId));
                continue;
            }
            expandFully(next, playerId, stepsLeft - 1, keys);
        }
    }

    boolean advanceToTurnOfPlayer(AbstractGameState gs, int playerId)
    {
        while (gs.isNotTerminalForPlayer(playerId) && gs.getCurrentPlayer() != playerId)
        {
            List<AbstractAction> actions = forwardModel.computeAvailableActions(gs, params.actionSpace);
            if (actions.isEmpty())
                return false;
            forwardModel.next(gs, actions.get(rnd.nextInt(actions.size())).copy());
            root.fmCallsCount++;
        }
        return gs.isNotTerminalForPlayer(playerId);
    }

    String stateKeyFor(AbstractGameState gs, int playerId)
    {
        IStateKey key = params.getStateKey();
        if (key instanceof IStateFeatureVector vector)
            return Arrays.toString(vector.doubleVector(gs, playerId));
        return String.valueOf(key.getKey(gs, playerId));
    }

    public AbstractAction bestAction()
    {
        double bestValue = -Double.MAX_VALUE;
        List<AbstractAction> best = new ArrayList<>();
        EmpoweredPlayerDecisionStats pds = statsFor(decisionPlayer);
        List<AbstractAction> availableActions = forwardModel.computeAvailableActions(state, params.actionSpace, decisionPlayer);

        for (AbstractAction action : availableActions)
        {
            EmpoweredActionStats stats = pds.actionValues.get(action);
            if (stats == null || childFor(action, decisionPlayer) == null)
                continue;
            double value = params.winOverride && stats.wins > 0 ? Double.POSITIVE_INFINITY : stats.states.size();
            if (value > bestValue)
            {
                bestValue = value;
                best.clear();
            }
            if (value == bestValue)
                best.add(action);
        }

        if (best.isEmpty())
            return availableActions.get(rnd.nextInt(availableActions.size()));
        return best.get(rnd.nextInt(best.size()));
    }

    void backUp(List<String> keys)
    {
        for (String key : keys)
        {
            UCTEmpowermentTreeNode n = this;
            while (n != null)
            {
                if (!n.reachableStates().add(key))
                    break;
                if (n.parent != null && !n.parent.reachableStates().contains(key))
                    n.parent.statsFor(decisionPlayer).actionValues.get(n.actionToReach).novel++;
                n = n.parent;
            }
        }

        double[] results = new double[openLoopState.getNPlayers()];
        nVisits++;
        for (UCTEmpowermentTreeNode n = this; n.parent != null; n = n.parent)
        {
            EmpoweredPlayerDecisionStats pds = n.parent.statsFor(decisionPlayer);
            for (AbstractAction action : pds.actionsFromOpenLoopState)
                pds.actionValues.get(action).validVisits++;
            pds.actionValues.get(n.actionToReach).update(results);
            n.parent.nVisits++;
        }
    }

    Set<String> reachableStates()
    {
        if (parent == null)
            return statsFor(decisionPlayer).states;
        return parent.statsFor(decisionPlayer).actionValues.get(actionToReach).states;
    }

    public EmpoweredPlayerDecisionStats statsFor(int actingPlayer)
    {
        return statsByPlayer.computeIfAbsent(actingPlayer, EmpoweredPlayerDecisionStats::new);
    }

    protected void setActionsFromOpenLoopState(AbstractGameState actionState)
    {
        openLoopState = actionState;
        if (actionState.isNotTerminalForPlayer(decisionPlayer) && actionState.getCurrentPlayer() == decisionPlayer)
            setActionsForPlayer(actionState, decisionPlayer);
        else
            statsFor(decisionPlayer).actionsFromOpenLoopState = new ArrayList<>();
    }

    protected void setActionsForPlayer(AbstractGameState actionState, int actingPlayer)
    {
        EmpoweredPlayerDecisionStats pds = statsFor(actingPlayer);
        pds.actionsFromOpenLoopState = forwardModel.computeAvailableActions(actionState, params.actionSpace, actingPlayer);
        for (AbstractAction action : pds.actionsFromOpenLoopState)
            pds.actionValues.computeIfAbsent(action, a -> new EmpoweredActionStats(actionState.getNPlayers()));
    }

    UCTEmpowermentTreeNode nextNodeInTree(AbstractAction chosen)
    {
        UCTEmpowermentTreeNode next = childFor(chosen, decisionPlayer);
        if (next != null)
            next.setActionsFromOpenLoopState(openLoopState);
        return next;
    }

    AbstractAction treePolicyAction()
    {
        EmpoweredPlayerDecisionStats pds = statsFor(decisionPlayer);
        List<AbstractAction> available = pds.actionsFromOpenLoopState;
        if (available.isEmpty())
            throw new AssertionError("treePolicyAction called with no available actions");

        List<AbstractAction> untried = new ArrayList<>();
        for (AbstractAction action : available)
        {
            EmpoweredActionStats stats = pds.actionValues.get(action);
            if (childFor(action, decisionPlayer) == null || stats == null || stats.nVisits == 0)
                untried.add(action);
        }
        if (!untried.isEmpty())
            return untried.get(rnd.nextInt(untried.size()));

        AbstractAction best = null;
        double bestValue = Double.NEGATIVE_INFINITY;
        double logN = Math.log(root.nVisits);
        for (AbstractAction action : available)
        {
            double value = ucbValue(pds.actionValues.get(action), logN) + rnd.nextDouble() * 1e-6;
            if (value > bestValue)
            {
                bestValue = value;
                best = action;
            }
        }
        return best;
    }

    double ucbValue(EmpoweredActionStats stats, double logN)
    {
        double exploit = (stats.states.size() + (params.noveltyBias ? stats.novel : 0)) / (double) stats.nVisits;
        double explore = params.K * Math.sqrt(logN / stats.nVisits);
        return exploit + explore;
    }

    protected UCTEmpowermentTreeNode expandNode(AbstractAction actionCopy, AbstractGameState nextState)
    {
        UCTEmpowermentTreeNode tn = createChildNode(actionCopy, nextState);
        UCTEmpowermentTreeNode[] newNodeArray = children.computeIfAbsent(actionCopy.copy(), a -> new UCTEmpowermentTreeNode[nextState.getNPlayers()]);
        newNodeArray[decisionPlayer] = tn;
        return tn;
    }

    protected UCTEmpowermentTreeNode createChildNode(AbstractAction actionCopy, AbstractGameState nextState)
    {
        UCTEmpowermentTreeNode retValue = new UCTEmpowermentTreeNode();
        retValue.instantiate(this, actionCopy, nextState);
        return retValue;
    }

    UCTEmpowermentTreeNode childFor(AbstractAction action, int playerId)
    {
        UCTEmpowermentTreeNode[] slots = children.get(action);
        return slots == null ? null : slots[playerId];
    }
}
