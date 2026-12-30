package com.hrms.organization;

import org.springframework.stereotype.Service;

@Service
public class TeamService extends CodeMasterService<Team> {

    public TeamService(TeamRepository repository) {
        super(repository, Team.class, "Team");
    }

    @Override
    protected String codeOf(Team entity) {
        return entity.getCode();
    }
}
