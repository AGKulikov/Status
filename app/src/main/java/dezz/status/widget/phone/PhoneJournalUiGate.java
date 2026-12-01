/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone;

/** UI-thread admission only: one read and one export, with lifecycle/clear result fencing. */
public final class PhoneJournalUiGate {
    public static final class Ticket {
        final long generation, revision, force;
        Ticket(long generation,long revision,long force){this.generation=generation;this.revision=revision;this.force=force;}
    }
    private boolean active, closed;
    private long generation, force, renderedRevision=Long.MIN_VALUE;
    private Ticket read, export;
    public void resume(){if(!closed){active=true;invalidate();}}
    public void pause(){active=false;invalidate();}
    public void close(){closed=true;active=false;invalidate();}
    public void invalidate(){generation++;renderedRevision=Long.MIN_VALUE;}
    public void forceRead(){force++;renderedRevision=Long.MIN_VALUE;}
    public boolean isActive(){return active&&!closed;}
    public boolean isCurrent(Ticket ticket){return ticket!=null&&isActive()&&ticket.generation==generation;}
    public Ticket beginRead(long revision){
        if(!isActive()||read!=null||renderedRevision==revision)return null;
        return read=new Ticket(generation,revision,force);
    }
    public boolean finishRead(Ticket ticket,boolean success){
        if(read!=ticket)return false;
        read=null;
        if(!success||!isCurrent(ticket))return false;
        if(ticket.force==force)renderedRevision=ticket.revision;
        return true;
    }
    public Ticket beginExport(){
        if(!isActive()||export!=null)return null;
        return export=new Ticket(generation,-1,-1);
    }
    public boolean finishExport(Ticket ticket){
        if(export!=ticket)return false;
        export=null;return isCurrent(ticket);
    }
}
