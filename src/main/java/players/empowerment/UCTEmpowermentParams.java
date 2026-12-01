package players.empowerment;

import core.interfaces.IStateKey;
import games.connect4.Connect4BoardStateVector;
import players.PlayerParameters;

import java.util.Arrays;

public class UCTEmpowermentParams extends PlayerParameters {
    public int horizon = 4;
    public double K = 0.01;
    public int fullExpansion = 0;
    public boolean noveltyBias = false;
    public boolean winOverride = false;
    public boolean aggregatedEmpowerment = false;
    public IStateKey stateKey = new Connect4BoardStateVector();

    public UCTEmpowermentParams()
    {
        addTunableParameter("horizon", 4, Arrays.asList(1,2,3,4,5,6));
        addTunableParameter("K", 0.01, Arrays.asList(0.01,0.03,0.1,0.3,1.0));
        addTunableParameter("fullExpansion", 0, Arrays.asList(0,1,2));
        addTunableParameter("noveltyBias", false, Arrays.asList(true, false));
        addTunableParameter("winOverride", false, Arrays.asList(true, false));
        addTunableParameter("aggregatedEmpowerment", false, Arrays.asList(true, false));
        addTunableParameter("stateKey", IStateKey.class, new Connect4BoardStateVector());
    }

    @Override
    public void _reset()
    {
        super._reset();
        horizon = (int)getParameterValue("horizon");
        K = (double)getParameterValue("K");
        fullExpansion = (int)getParameterValue("fullExpansion");
        noveltyBias = (boolean)getParameterValue("noveltyBias");
        winOverride = (boolean)getParameterValue("winOverride");
        aggregatedEmpowerment = (boolean)getParameterValue("aggregatedEmpowerment");
        stateKey = (IStateKey)getParameterValue("stateKey");
    }
    @Override
    protected UCTEmpowermentParams _copy()
    {
        return new UCTEmpowermentParams();
    }

    public IStateKey getStateKey()
    {
        return stateKey;
    }
    @Override
    public UCTEmpowermentPlayer instantiate() {
        return new UCTEmpowermentPlayer((UCTEmpowermentParams) this.copy());
    }
}
