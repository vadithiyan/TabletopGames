package players.empowerment;

import core.AbstractGameState;
import core.AbstractPlayer;
import core.actions.AbstractAction;

import java.util.List;
import java.util.Random;

public class UCTEmpowermentPlayer extends AbstractPlayer {

    protected  UCTEmpowermentTreeNode root;

    public UCTEmpowermentPlayer()
    {
        this(System.currentTimeMillis());
    }
    public UCTEmpowermentPlayer(long seed)
    {
        super(new UCTEmpowermentParams(), "Empowerment_UCT");
        parameters.setRandomSeed(seed);
        rnd = new Random(seed);
    }
    public UCTEmpowermentPlayer(UCTEmpowermentParams params)
    {
        super(params, "Empowerment_UCT");
        rnd = new Random(params.getRandomSeed());
    }
    @Override
    public AbstractAction _getAction(AbstractGameState gameState, List<AbstractAction> actions) {
        if(actions.size()==1)
            return actions.getFirst();
        long currentTimeNano = System.nanoTime();

        createRootNode(gameState);
        long timeTaken = System.nanoTime()-currentTimeNano;

        root.search(timeTaken/1000000);

        return root.bestAction().copy();
    }

    protected void createRootNode(AbstractGameState gameState)
    {
        root = UCTEmpowermentTreeNode.createRootNode(this, gameState, rnd);
    }
    @Override
    public UCTEmpowermentParams getParameters() {
        return (UCTEmpowermentParams) parameters;
    }

    @Override
    public UCTEmpowermentPlayer copy() {
        UCTEmpowermentPlayer retValue = new UCTEmpowermentPlayer((UCTEmpowermentParams) parameters.copy());
        retValue.setName(toString());
        return retValue;
    }
}
