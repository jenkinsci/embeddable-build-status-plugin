package org.jenkinsci.plugins.badge.dsl;

import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.CoreMatchers.not;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.jenkinsci.plugins.badge.EmbeddableBadgeConfig;
import org.jenkinsci.plugins.badge.actions.EmbeddableBadgeConfigsAction;
import org.jenkinsci.plugins.workflow.cps.CpsFlowDefinition;
import org.jenkinsci.plugins.workflow.cps.SnippetizerTester;
import org.jenkinsci.plugins.workflow.job.WorkflowJob;
import org.jenkinsci.plugins.workflow.job.WorkflowRun;
import org.jenkinsci.plugins.workflow.steps.StepConfigTester;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

@WithJenkins
class AddEmbeddableBadgeConfigStepJenkinsRuleTest {

    // JenkinsRule startup cost is high on Windows
    private static JenkinsRule j;

    @BeforeAll
    static void beforeAll(JenkinsRule rule) {
        j = rule;
    }

    @Test
    void testSnippetDocGeneration() throws Exception {
        SnippetizerTester.assertDocGeneration(AddEmbeddableBadgeConfigStep.class);
    }

    @Test
    void testSnippetizerRoundTripIdOnly() throws Exception {
        AddEmbeddableBadgeConfigStep step = new AddEmbeddableBadgeConfigStep("my-id");
        new SnippetizerTester(j).assertRoundTrip(step, "addEmbeddableBadgeConfiguration 'my-id'");
    }

    @Test
    void testSnippetizerRoundTripWithRunningStatusOmitsComputedColors() throws Exception {
        AddEmbeddableBadgeConfigStep step = new AddEmbeddableBadgeConfigStep("my-id");
        step.setStatus("running");
        new SnippetizerTester(j)
                .assertRoundTrip(step, "addEmbeddableBadgeConfiguration id: 'my-id', status: 'running'");
    }

    @Test
    void testSnippetizerRoundTripAllFields() throws Exception {
        AddEmbeddableBadgeConfigStep step = new AddEmbeddableBadgeConfigStep("my-id");
        step.setSubject("Tests");
        step.setStatus("passing");
        step.setColor("brightgreen");
        step.setAnimatedOverlayColor("green");
        step.setLink("https://example.com/build");

        new SnippetizerTester(j)
                .assertRoundTrip(
                        step,
                        "addEmbeddableBadgeConfiguration animatedOverlayColor: 'green', color: 'brightgreen', id: 'my-id', link: 'https://example.com/build', status: 'passing', subject: 'Tests'");
    }

    @Test
    void testGenerateSnippetIgnoresEmptyOptionalFormInputs() throws Exception {
        String json = "{"
                + "'stapler-class': 'org.jenkinsci.plugins.badge.dsl.AddEmbeddableBadgeConfigStep', "
                + "'$class': 'org.jenkinsci.plugins.badge.dsl.AddEmbeddableBadgeConfigStep', "
                + "'id': 'my-id', "
                + "'subject': '', "
                + "'status': '', "
                + "'color': '', "
                + "'animatedOverlayColor': '', "
                + "'link': ''"
                + "}";
        new SnippetizerTester(j).assertGenerateSnippet(json, "addEmbeddableBadgeConfiguration 'my-id'", null);
    }

    @Test
    void testConfigRoundTrip() throws Exception {
        StepConfigTester configTester = new StepConfigTester(j);

        AddEmbeddableBadgeConfigStep minimal = new AddEmbeddableBadgeConfigStep("minimal-id");
        AddEmbeddableBadgeConfigStep minimalRoundTrip = configTester.configRoundTrip(minimal);
        assertEquals("minimal-id", minimalRoundTrip.getId());
        assertNull(minimalRoundTrip.getSubject());
        assertNull(minimalRoundTrip.getStatus());
        assertNull(minimalRoundTrip.getColor());
        assertNull(minimalRoundTrip.getAnimatedOverlayColor());
        assertNull(minimalRoundTrip.getLink());

        AddEmbeddableBadgeConfigStep running = new AddEmbeddableBadgeConfigStep("running-id");
        running.setStatus("running");
        AddEmbeddableBadgeConfigStep runningRoundTrip = configTester.configRoundTrip(running);
        assertEquals("running-id", runningRoundTrip.getId());
        assertEquals("running", runningRoundTrip.getStatus());
        assertNull(runningRoundTrip.getColor());
        assertNull(runningRoundTrip.getAnimatedOverlayColor());

        AddEmbeddableBadgeConfigStep full = new AddEmbeddableBadgeConfigStep("full-id");
        full.setSubject("Build");
        full.setStatus("passing");
        full.setColor("brightgreen");
        full.setAnimatedOverlayColor("green");
        full.setLink("https://example.com");
        AddEmbeddableBadgeConfigStep fullRoundTrip = configTester.configRoundTrip(full);
        assertEquals("full-id", fullRoundTrip.getId());
        assertEquals("Build", fullRoundTrip.getSubject());
        assertEquals("passing", fullRoundTrip.getStatus());
        assertEquals("brightgreen", fullRoundTrip.getColor());
        assertEquals("green", fullRoundTrip.getAnimatedOverlayColor());
        assertEquals("https://example.com", fullRoundTrip.getLink());
    }

    @Test
    void testGeneratedPipelineStepExecutionAndBadgeStatusMutation(TestInfo info) throws Exception {
        WorkflowJob job = j.createProject(
                WorkflowJob.class,
                "pipeline-" + info.getTestMethod().orElseThrow().getName());
        job.setDefinition(new CpsFlowDefinition(
                "def badge = addEmbeddableBadgeConfiguration id: 'build-badge', status: 'running'\n"
                        + "badge.setStatus('passing')\n",
                true));

        WorkflowRun run = j.buildAndAssertSuccess(job);
        EmbeddableBadgeConfigsAction action = run.getAction(EmbeddableBadgeConfigsAction.class);
        assertNotNull(action);
        EmbeddableBadgeConfig config = action.getConfig("build-badge");
        assertNotNull(config);
        assertEquals("passing", config.getStatus());
        assertEquals("brightgreen", config.getColor());
        assertNull(config.getAnimatedOverlayColor());

        try (JenkinsRule.WebClient webClient = j.createWebClient()) {
            String url = j.getURL().toString() + "buildStatus/icon?job=" + job.getFullName() + "&config=build-badge";
            String svg = webClient.getJSON(url).getContentAsString();
            assertThat(svg, containsString("<svg "));
            assertThat(svg, containsString("fill=\"#44cc11\""));
            assertThat(svg, containsString(">passing<"));
            assertThat(svg, not(containsString("fill=\"\"")));
        }
    }
}
