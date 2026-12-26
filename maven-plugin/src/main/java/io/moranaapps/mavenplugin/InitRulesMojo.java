package io.moranaapps.mavenplugin;

import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.apache.maven.project.MavenProject;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

@Mojo(name = "init-rules", threadSafe = true)
public class InitRulesMojo extends AbstractMojo {

    @Parameter(defaultValue = "${project}", readonly = true, required = true)
    private MavenProject project;

    @Parameter(property = "jmf.localRules", defaultValue = "${project.basedir}/jmf-rules.txt")
    private File localRules;

    @Parameter(property = "jmf.overwrite", defaultValue = "false")
    private boolean overwrite;

    public void execute() throws MojoExecutionException, MojoFailureException {
        if (localRules.exists() && !overwrite) {
            getLog().info("Rules file exists: " + localRules.getAbsolutePath());
            getLog().info("To replace, use: -Djmf.overwrite=true");
            return;
        }

        createRulesFile();
    }

    private void createRulesFile() throws MojoExecutionException {
        File templateRef = new File(project.getBasedir(), "jmf-rules.template.txt");
        
        getLog().info("Generating rules file: " + localRules.getAbsolutePath());
        
        // Ensure parent directory exists
        File parentDir = localRules.getParentFile();
        if (parentDir != null && !parentDir.exists()) {
            try {
                Files.createDirectories(parentDir.toPath());
            } catch (IOException ex) {
                throw new MojoExecutionException("Failed to create parent directory: " + parentDir, ex);
            }
        }
        
        try {
            if (templateRef.exists()) {
                Files.copy(templateRef.toPath(), localRules.toPath(), 
                          StandardCopyOption.REPLACE_EXISTING);
                getLog().info("Rules file created from project template");
            } else {
                // Try bundled template from plugin resources
                try (InputStream in = InitRulesMojo.class.getClassLoader()
                        .getResourceAsStream("jmf-rules.template.txt")) {
                    if (in != null) {
                        Files.copy(in, localRules.toPath(), StandardCopyOption.REPLACE_EXISTING);
                        getLog().info("Rules file created from bundled template");
                    } else {
                        getLog().warn("No rules template found in project or plugin resources");
                        getLog().info("Creating basic rules file");
                        writeBasicRules();
                    }
                }
            }
        } catch (IOException ex) {
            throw new MojoExecutionException("Rules file creation failed", ex);
        }
    }

    private void writeBasicRules() throws IOException {
        String basicRules = "# jacoco-method-filter — Rules Configuration\n" +
                           "# [jmf:1.0.0]\n" +
                           "#\n" +
                           "# Define coverage filter rules below.\n" +
                           "# Syntax: <class_pattern>#<method_pattern>(<descriptor_pattern>) [FLAGS]\n" +
                           "#\n" +
                           "# Common examples:\n" +
                           "# *#canEqual(Ljava/lang/Object;)Z  id:case-canequal\n" +
                           "# *.model.*#equals(*)              id:case-equals\n" +
                           "# *.model.*#hashCode(*)            id:case-hashcode\n" +
                           "# *.model.*#toString(*)            id:case-tostring\n" +
                           "#\n" +
                           "# Project-specific rules:\n\n";
        
        try (FileOutputStream out = new FileOutputStream(localRules)) {
            out.write(basicRules.getBytes(StandardCharsets.UTF_8));
        }
    }
}
