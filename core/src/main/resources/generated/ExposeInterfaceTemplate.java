package <PACKAGE>;

import com.google.common.base.Preconditions;

public interface <PLUGIN>API {
  <el>
  <TYPE> <GETTER>();
  </el>

  final class Provider {
    private static <PLUGIN>API instance;

    private Provider() {}

    /**
     * Retrieves the instance of the <PLUGIN>API. This method will throw an exception if the instance has not been set yet.
     *
     * @return The instance of the <PLUGIN>API
     * @throws IllegalStateException if the instance has not been set yet
     */
    public static <PLUGIN>API getInstance() {
      Preconditions.checkState(instance != null, "<PLUGIN>API is not available. Check that its plugin is installed and "
          + "enabled, and that it is declared as a dependency that loads before the plugin using it");
      return instance;
    }

    /**
     * Sets the instance of the <PLUGIN>API. This method should only be called once during plugin initialization.
     *
     * @param newInstance The instance of the <PLUGIN>API to set
     * @throws IllegalArgumentException if the instance has already been set or if the newInstance is null
     */
    public static void setInstance(final <PLUGIN>API newInstance) {
      Preconditions.checkNotNull(newInstance, "<PLUGIN>API instance cannot be null");
      Preconditions.checkArgument(instance == null, "<PLUGIN>API instance has already been set");
      Provider.instance = newInstance;
    }

    /**
     * Releases the <PLUGIN>API when its plugin is disabled. Does nothing if another instance has replaced it.
     *
     * @param expected The instance to release
     */
    public static void clearInstance(final <PLUGIN>API expected) {
      if (instance == expected) {
        instance = null;
      }
    }
  }
}