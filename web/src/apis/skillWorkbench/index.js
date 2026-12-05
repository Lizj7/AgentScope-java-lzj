import {
    postJson,
    postFile,
    postForm,
    getFile,
    putJson,
    get,
    deleteJson
  } from "../../plugin/request";

export function importPackage(data) {
    const params = {
        url: `/api/v1/skill-builder/sessions/import`,
        data,
    };
    return postFile(params);
}

export function skillsList(data) {
    const params = {
        url: "/api/v1/skills",
        data
    };
    return get(params);
}

export function mcpServers() {
    const params = {
        url: "/api/v1/mcp-servers",
    };
    return get(params);
}

export function createSkill(data) {
    const params = {
        url: "/api/v1/skills",
        data
    };
    return postJson(params);
}

export function createVersionSkill(data) {
    const params = {
        url: `/api/v1/skills/${data.skillId}/versions`,
        data
    };
    return postJson(params);
}

export function skillPublish(data) {
    const params = {
        url: `/api/v1/skill-builder/sessions/${data.id}/publish`,
        data
    };
    return postJson(params);
}

export function skillPublishVersion(data) {
    const params = {
        url: `/api/v1/skill-builder/sessions/${data.id}/publish-version/${data.existingSkillId}`,
        data
    };
    return postJson(params);
}

export function deleteSkill(data) {
    const params = {
        url: `/api/v1/skills/${data.skillId}`,
        data
    };
    return deleteJson(params);
}

export function deleteSkillVersion(data) {
    const params = {
        url: `/api/v1/skills/${data.skillId}/versions/${data.versionId}`,
        data
    };
    return deleteJson(params);
}


export function skillBuilderSessions(data) {
    const params = {
        url: `/api/v1/skill-builder/sessions`,
        data
    };
    return postJson(params);
}

export function skillPreviewFile(data) {
    const params = {
        url: `/api/v1/skills/previewFile`,
        data
    };
    return get(params);
}

export function skillFindRoleList() {
    const params = {
        url: '/role/findRoleList'
    };
    return get(params);
}