package git.artdeell.mojo.data;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Class providing value modify callbacks across all the app
 * to allow easy thread safe implementations of UI update without context leak
 * It is also perfectly engineered to make it unpleasant to use.
 *
 * This class uses a singleton pattern to simplify access to it
 */
@SuppressWarnings({"rawtypes", "unchecked"})
public final class DataBus {
    // No unwanted instantiation
    private DataBus(){}

    // Singleton instance
    private static volatile DataBus sDataBusSingleton = null;

    // Store the key-value pair
    private final Map<String, Object> mValueMap = new ConcurrentHashMap<>();

    // Store what each DataBusListener listen to
    private final Map<String, ConcurrentLinkedQueue<WeakReference<DataBusListener>>> mListenerMap = new ConcurrentHashMap<>();

    // All public methods will pass through this one
    private static DataBus getInstance(){
        if(sDataBusSingleton == null){
            synchronized(DataBus.class){
                if(sDataBusSingleton == null){
                    sDataBusSingleton = new DataBus();
                }
            }
        }
        return sDataBusSingleton;
    }

    /**
     * Set the value associated to a key and trigger all listeners
     * @param key The key
     * @param value The value
     */
    public static void setValue(String key, Object value){
        if(value == null || key == null) return; // null values create an NPE on insertion

        getInstance().mValueMap.put(key, value);
        ConcurrentLinkedQueue<WeakReference<DataBusListener>> extraListenerList = getInstance().mListenerMap.get(key);
        if(extraListenerList == null) return; //No listeners
        for(WeakReference<DataBusListener> listener : extraListenerList){
            if(listener.get() == null){
                extraListenerList.remove(listener);
                continue;
            }

            //Notify the listener about a state change and remove it if asked for
            if(listener.get().onValueSet(key, value)){
                DataBus.removeDataListenerFromValue(key, listener.get());
            }
        }
    }

    /** @return The value behind the key */
    public static Object getValue(String key){
        return getInstance().mValueMap.get(key);
    }

    /** @return The value behind the key, or the default value */
    public static Object getValue(String key, Object defaultValue){
        Object value = getInstance().mValueMap.get(key);
        return value != null ? value : defaultValue;
    }

    /** Remove the key and its value from the valueMap */
    public static void removeValue(String key){
        getInstance().mValueMap.remove(key);
    }

    public static Object consumeValue(String key){
        Object value = getInstance().mValueMap.get(key);
        getInstance().mValueMap.remove(key);
        return value;
    }

    /** Remove all values */
    public static void removeAllValues(){
        getInstance().mValueMap.clear();
    }

    /**
     * Link an ExtraListener to a value
     * @param key The value key to look for
     * @param listener The ExtraListener to link
     */
    public static void addDataListener(String key, DataBusListener listener){
        ConcurrentLinkedQueue<WeakReference<DataBusListener>> listenerList = getInstance().mListenerMap.get(key);
        // Look for new sets
        if(listenerList == null){
            listenerList = new ConcurrentLinkedQueue<>();
            getInstance().mListenerMap.put(key, listenerList);
        }

        // This is kinda naive, I should look for duplicates
        listenerList.add(new WeakReference<>(listener));
    }

    /**
     * Unlink an DataBusListener from a value.
     * Unlink null references found along the way
     * @param key The value key to ignore now
     * @param listener The DataBusListener to unlink
     */
    public static void removeDataListenerFromValue(String key, DataBusListener listener){
        ConcurrentLinkedQueue<WeakReference<DataBusListener>> listenerList = getInstance().mListenerMap.get(key);
        // Look for new sets
        if(listenerList == null){
            listenerList = new ConcurrentLinkedQueue<>();
            getInstance().mListenerMap.put(key, listenerList);
        }

        // Removes all occurrences of ExtraListener and all null references
        for(WeakReference<DataBusListener> listenerWeakReference : listenerList){
            DataBusListener actualListener = listenerWeakReference.get();

            if(actualListener == null || actualListener == listener){
                listenerList.remove(listenerWeakReference);
            }
        }
    }

    /**
     * Unlink all DataBusListeners from a value
     * @param key The key to which DataBusListener are linked
     */
    public static void removeAllDataListenersFromValue(String key){
        ConcurrentLinkedQueue<WeakReference<DataBusListener>> listenerList = getInstance().mListenerMap.get(key);
        // Look for new sets
        if(listenerList == null){
            listenerList = new ConcurrentLinkedQueue<>();
            getInstance().mListenerMap.put(key, listenerList);
        }

        listenerList.clear();
    }

    /**
     * Remove all DataBusListeners from listening to any value
     */
    public static void removeAllDataListeners(){
        getInstance().mListenerMap.clear();
    }

}