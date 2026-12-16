package com.eventmanagement.system.service;

import com.eventmanagement.system.entity.College;
import com.eventmanagement.system.repository.CollegeRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Idempotently seeds Karnataka colleges on startup without touching existing records. */
@Component
public class KarnatakaCollegeSeeder implements CommandLineRunner {

    private record SeedCollege(String name, String type, String city) {}

    private static final List<SeedCollege> KARNATAKA_COLLEGES = List.of(
            new SeedCollege("RV College of Engineering (RVCE)", "Engineering", "Bengaluru"),
            new SeedCollege("BMS College of Engineering (BMSCE)", "Engineering", "Bengaluru"),
            new SeedCollege("MS Ramaiah Institute of Technology (MSRIT)", "Engineering", "Bengaluru"),
            new SeedCollege("PES University", "University", "Bengaluru"),
            new SeedCollege("University Visvesvaraya College of Engineering (UVCE)", "Engineering", "Bengaluru"),
            new SeedCollege("Bangalore Institute of Technology (BIT)", "Engineering", "Bengaluru"),
            new SeedCollege("Dayananda Sagar College of Engineering (DSCE)", "Engineering", "Bengaluru"),
            new SeedCollege("Nitte Meenakshi Institute of Technology (NMIT)", "Engineering", "Bengaluru"),
            new SeedCollege("BMS Institute of Technology and Management (BMSIT)", "Engineering", "Bengaluru"),
            new SeedCollege("CMR Institute of Technology (CMRIT)", "Engineering", "Bengaluru"),
            new SeedCollege("New Horizon College of Engineering", "Engineering", "Bengaluru"),
            new SeedCollege("RNS Institute of Technology (RNSIT)", "Engineering", "Bengaluru"),
            new SeedCollege("BNM Institute of Technology (BNMIT)", "Engineering", "Bengaluru"),
            new SeedCollege("Christ University", "University", "Bengaluru"),
            new SeedCollege("Jain (Deemed-to-be University)", "University", "Bengaluru"),
            new SeedCollege("International Institute of Information Technology Bangalore (IIIT-B)", "Institute", "Bengaluru"),
            new SeedCollege("Indian Institute of Science (IISc)", "Institute", "Bengaluru"),
            new SeedCollege("Mount Carmel College", "Degree", "Bengaluru"),
            new SeedCollege("St. Joseph's University", "University", "Bengaluru"),
            new SeedCollege("National Institute of Technology Karnataka (NITK)", "Engineering", "Surathkal, Mangaluru"),
            new SeedCollege("St Joseph Engineering College (SJEC)", "Engineering", "Mangaluru"),
            new SeedCollege("Sahyadri College of Engineering & Management", "Engineering", "Mangaluru"),
            new SeedCollege("Manipal Institute of Technology (MIT)", "Engineering", "Manipal"),
            new SeedCollege("JSS Science and Technology University (SJCE)", "University", "Mysuru"),
            new SeedCollege("The National Institute of Engineering (NIE)", "Engineering", "Mysuru"),
            new SeedCollege("Vidyavardhaka College of Engineering (VVCE)", "Engineering", "Mysuru"),
            new SeedCollege("University of Mysore", "University", "Mysuru"),
            new SeedCollege("KLE Technological University (BVBCET)", "University", "Hubballi"),
            new SeedCollege("SDM College of Engineering and Technology", "Engineering", "Dharwad"),
            new SeedCollege("Karnatak University", "University", "Dharwad"),
            new SeedCollege("KLS Gogte Institute of Technology (GIT)", "Engineering", "Belagavi"),
            new SeedCollege("Visvesvaraya Technological University (VTU)", "University", "Belagavi"),
            new SeedCollege("Siddaganga Institute of Technology (SIT)", "Engineering", "Tumakuru"),
            new SeedCollege("Bapuji Institute of Engineering & Technology (BIET)", "Engineering", "Davangere"),
            new SeedCollege("PDA College of Engineering", "Engineering", "Kalaburagi"),
            new SeedCollege("Malnad College of Engineering (MCE)", "Engineering", "Hassan"),
            new SeedCollege("Basaveshwar Engineering College (BEC)", "Engineering", "Bagalkot"),
            new SeedCollege("JNN College of Engineering (JNNCE)", "Engineering", "Shivamogga"),
            new SeedCollege("PES College of Engineering (PESCE)", "Engineering", "Mandya"),
            new SeedCollege("Rao Bahadur Y Mahabaleswarappa Engineering College", "Engineering", "Ballari")
    );

    private final CollegeRepository collegeRepository;

    public KarnatakaCollegeSeeder(CollegeRepository collegeRepository) {
        this.collegeRepository = collegeRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        for (SeedCollege seed : KARNATAKA_COLLEGES) {
            if (collegeRepository.findFirstByCollegeNameIgnoreCase(seed.name()).isEmpty()) {
                College c = new College();
                c.setCollegeName(seed.name());
                c.setCollegeType(seed.type());
                c.setCity(seed.city());
                c.setState("Karnataka");
                c.setActive(true);
                collegeRepository.save(c);
            }
        }
    }
}
