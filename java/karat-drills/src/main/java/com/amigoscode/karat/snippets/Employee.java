package com.amigoscode.karat.snippets;

import java.util.Date;

/** Theory question: "What design pattern is this program missing?" */
public class Employee {

    private final Date joiningDate;

    public Employee(Date joiningDate) {
        this.joiningDate = joiningDate == null ? null : new Date(joiningDate.getTime());
    }

    /** The day the employee joined. Nobody outside this class may change it. */
    public Date getJoiningDate() {
        return joiningDate == null ? null : new Date(joiningDate.getTime());
    }
}
