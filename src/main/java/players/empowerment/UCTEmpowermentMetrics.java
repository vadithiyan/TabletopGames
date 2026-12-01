package players.empowerment;

import core.interfaces.IGameEvent;
import evaluation.listeners.MetricsGameListener;
import evaluation.metrics.AbstractMetric;
import evaluation.metrics.Event;
import evaluation.metrics.IMetricsCollection;

import java.util.*;

public class UCTEmpowermentMetrics implements IMetricsCollection {

    public static class GameStats extends AbstractMetric {

        @Override
        protected boolean _run(MetricsGameListener listener, Event e, Map<String, Object> records)
        {
            records.put("Turns", e.state.getGameTick());
            return true;
        }

        @Override
        public Set<IGameEvent> getDefaultEventTypes()
        {
            return Collections.singleton(Event.GameEvent.GAME_OVER);
        }

        @Override
        public Map<String, Class<?>> getColumns(int nPlayersPerGame, Set<String> playerNames) {
            Map<String, Class<?>> cols = new HashMap<>();
            cols.put("Turns", Integer.class);
            return cols;
        }
    }
}
