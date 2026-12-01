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
    kindCluster: 'dev'
)
