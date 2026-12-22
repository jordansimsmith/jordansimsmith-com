package com.jordansimsmith.testcontainers;

import com.google.common.base.Preconditions;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.ImageNameSubstitutor;
import org.testcontainers.utility.TestcontainersConfiguration;

public class LoadedImageNameSubstitutor extends ImageNameSubstitutor {

  @Override
  public DockerImageName apply(DockerImageName original) {
    var imageName = original.getUnversionedPart();
    if (imageName.equals("testcontainers/ryuk")) {
      return LoadedImage.loadImage(
          TestcontainersConfiguration.getInstance()
              .getClasspathProperties()
              .getProperty("ryuk.image.name"),
          TestcontainersConfiguration.getInstance()
              .getClasspathProperties()
              .getProperty("ryuk.image.loader"));
    }

    if (imageName.equals("alpine")) {
      return LoadedImage.loadImage(
          TestcontainersConfiguration.getInstance()
              .getClasspathProperties()
              .getProperty("alpine.image.name"),
          TestcontainersConfiguration.getInstance()
              .getClasspathProperties()
              .getProperty("alpine.image.loader"));
    }

    var loadedPrefix =
        TestcontainersConfiguration.getInstance()
            .getClasspathProperties()
            .getProperty("loaded.image.prefix");
    Preconditions.checkNotNull(loadedPrefix);
    if (imageName.startsWith(loadedPrefix)) {
      return original;
    }

    throw new IllegalArgumentException(
        "All images must be loaded, refusing to resolve image:" + original);
  }

  @Override
  protected String getDescription() {
    return this.getClass().toString();
  }
}
