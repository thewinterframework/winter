// This file is generated automatically by thewinterframework. Do not modify this file manually.
package <PACKAGE_NAME>;

import com.thewinterframework.processor.wire.ClassListWire;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

public class <CLASS_NAME> implements ClassListWire {
  @Override
  public List<Class<?>> getWiredClasses() {
    return getWiredClasses(plugin -> true);
  }

  @Override
  public List<Class<?>> getWiredClasses(Predicate<String> pluginInstalled) {
    final List<Class<?>> classes = new ArrayList<>();
<WIRED_CLASSES>
    return List.copyOf(classes);
  }

  @Override
  public Map<String, String> getRequiredPlugins() {
    return Map.ofEntries(<REQUIRED_PLUGINS>);
  }
}
