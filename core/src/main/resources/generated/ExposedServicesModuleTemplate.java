// This file is generated automatically by thewinterframework. Do not modify this file manually.
package <PACKAGE_NAME>;

import com.google.inject.Binder;
import com.google.inject.Provider;
import com.thewinterframework.plugin.module.PluginModule;
import com.thewinterframework.service.ExposedServices;

/** Binds the services other plugins expose to the instances those plugins own. */
public final class <CLASS_NAME> implements PluginModule {
  @Override
  public void configure(final Binder binder) {
<INSTALLS>
  }
<PROVIDERS>
}
