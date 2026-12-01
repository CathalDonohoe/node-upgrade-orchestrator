// CI/CD for this service, using the shared pipeline from
// https://github.com/CathalDonohoe/jenkins-pipeline-library
//
// Stages: build & test -> build image -> load into kind -> Helm deploy -> smoke test
@Library('pipeline-library') _

javaServicePipeline(
    imageName: 'node-upgrade-orchestrator',
    chart: 'helm/node-upgrade-orchestrator',
    release: 'node-upgrade-orchestrator',
    port: 8081,
    healthPath: '/actuator/health/readiness',
    kindCluster: 'dev',
    // Process tests start Camunda with Testcontainers, which can't be reached
    // from inside the local Jenkins container. GitHub Actions runs them on
    // every push; this pipeline runs the unit tests and smoke-tests the deployment.
    mavenGoals: 'verify -DexcludedGroups=process'
)
