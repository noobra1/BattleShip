#!/bin/bash

# Absolute path to JDK 22 installation
export JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-22.jdk/Contents/Home

# Prepend JDK 22 bin to PATH for java/javac/mvn
export PATH=$JAVA_HOME/bin:$PATH

# JavaFX 24 SDK lib folder path (adjust if needed)
JAVA_FX_LIB=/Users/shafi/Downloads/javafx-sdk-24.0.1/lib

# Project root folder — adjust if you run script outside project root
PROJECT_ROOT=/Users/shafi/Documents/visual_project/BattleShip

# Navigate to project root
cd "$PROJECT_ROOT" || exit 1

# Clean and compile project with Maven (using JDK 22 from PATH/JAVA_HOME)
mvn clean compile

if [ $? -ne 0 ]; then
  echo "Maven compile failed. Aborting."
  exit 1
fi

# Run JavaFX application explicitly using JDK 22 java binary with JavaFX modules
"$JAVA_HOME/bin/java" --module-path "$JAVA_FX_LIB" --add-modules javafx.controls,javafx.fxml -cp target/classes com.battleship.Main
